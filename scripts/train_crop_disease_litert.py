#!/usr/bin/env python3
"""
Train, temperature-calibrate, quantize, and export an offline crop-disease LiteRT (.tflite)
image classifier (MobileNetV3-Small or EfficientNet-Lite0) for "সুস্থ ফসল" (Sustho Foshol).

Usage example:
  python3 scripts/train_crop_disease_litert.py \
      --data-dir /path/to/dataset \
      --output-dir app/src/main/assets \
      --backbone mobilenet_v3_small \
      --quantize float16 \
      --epochs 15

Expected dataset layout:
  dataset/
    train/<guideId>/*.jpg
    val/<guideId>/*.jpg
where <guideId> matches IDs in app/src/main/assets/crop_disease_labels.json.
"""

import argparse
import json
import math
from pathlib import Path
from typing import Dict, List, Tuple

import numpy as np
import tensorflow as tf


def load_label_template(labels_path: Path) -> Dict:
    if labels_path.is_file():
        return json.loads(labels_path.read_text(encoding="utf-8"))
    return {
        "modelAsset": "crop_disease_classifier.tflite",
        "inputSize": 224,
        "normMean": 127.5,
        "normStd": 127.5,
        "temperature": 1.0,
        "classes": [],
    }


def build_datasets(
    data_dir: Path,
    class_names: List[str],
    img_size: int,
    batch_size: int,
) -> Tuple[tf.data.Dataset, tf.data.Dataset]:
    train_dir = data_dir / "train"
    val_dir = data_dir / "val"
    if not train_dir.is_dir() or not val_dir.is_dir():
        raise FileNotFoundError(f"Expected 'train/' and 'val/' subdirectories under {data_dir}")

    train_ds = tf.keras.utils.image_dataset_from_directory(
        train_dir,
        labels="inferred",
        label_mode="int",
        class_names=class_names,
        image_size=(img_size, img_size),
        batch_size=batch_size,
        shuffle=True,
        seed=42,
    )
    val_ds = tf.keras.utils.image_dataset_from_directory(
        val_dir,
        labels="inferred",
        label_mode="int",
        class_names=class_names,
        image_size=(img_size, img_size),
        batch_size=batch_size,
        shuffle=False,
    )
    autotune = tf.data.AUTOTUNE
    return train_ds.prefetch(autotune), val_ds.prefetch(autotune)


def build_model(num_classes: int, img_size: int, backbone_name: str) -> tf.keras.Model:
    inputs = tf.keras.Input(shape=(img_size, img_size, 3), dtype=tf.float32)
    aug = tf.keras.Sequential(
        [
            tf.keras.layers.RandomFlip("horizontal_and_vertical"),
            tf.keras.layers.RandomRotation(0.12),
            tf.keras.layers.RandomZoom(0.1),
            tf.keras.layers.RandomContrast(0.12),
        ],
        name="field_augmentation",
    )(inputs)

    if backbone_name == "efficientnet_lite0":
        # Compatible input scaling [-1, 1] matching Android LiteRtCropClassifier
        x = tf.keras.layers.Rescaling(scale=1.0 / 127.5, offset=-1.0)(aug)
        base = tf.keras.applications.EfficientNetB0(
            include_top=False,
            weights="imagenet",
            input_shape=(img_size, img_size, 3),
        )
    else:
        # Default: MobileNetV3-Small (~2.5-3.5 MB quantized, fast on budget Android CPUs)
        x = tf.keras.layers.Rescaling(scale=1.0, offset=0.0)(aug)
        base = tf.keras.applications.MobileNetV3Small(
            include_top=False,
            weights="imagenet",
            input_shape=(img_size, img_size, 3),
            include_preprocessing=True,
        )

    base.trainable = False
    feats = base(x, training=False)
    pooled = tf.keras.layers.GlobalAveragePooling2D()(feats)
    dropped = tf.keras.layers.Dropout(0.25)(pooled)
    # Emit raw logits (from_logits=True) so temperature scaling works cleanly in LiteRT
    logits = tf.keras.layers.Dense(num_classes, activation=None, name="logits")(dropped)
    return tf.keras.Model(inputs=inputs, outputs=logits, name="crop_disease_classifier")


def optimize_temperature(val_logits: np.ndarray, val_labels: np.ndarray) -> float:
    log_temp = tf.Variable(0.0, dtype=tf.float32)
    optimizer = tf.keras.optimizers.Adam(learning_rate=0.05)
    logits_t = tf.constant(val_logits, dtype=tf.float32)
    labels_t = tf.constant(val_labels, dtype=tf.int32)

    for _ in range(150):
        with tf.GradientTape() as tape:
            temperature = tf.exp(log_temp)
            loss = tf.reduce_mean(
                tf.nn.sparse_softmax_cross_entropy_with_logits(
                    labels=labels_t,
                    logits=logits_t / temperature,
                )
            )
        grads = tape.gradient(loss, [log_temp])
        optimizer.apply_gradients(zip(grads, [log_temp]))

    return float(np.clip(math.exp(float(log_temp.numpy())), 0.25, 5.0))


def convert_to_litert_bytes(
    model: tf.keras.Model,
    quantize: str,
    val_ds: tf.data.Dataset,
) -> bytes:
    # Build inference-only wrapper taking normalized [-1, 1] float32 input matching LiteRtCropClassifier
    img_size = int(model.input_shape[1])
    infer_in = tf.keras.Input(shape=(img_size, img_size, 3), dtype=tf.float32)
    rescaled_255 = (infer_in * 127.5) + 127.5
    logits_out = model(rescaled_255, training=False)
    infer_model = tf.keras.Model(inputs=infer_in, outputs=logits_out)

    converter = tf.lite.TFLiteConverter.from_keras_model(infer_model)
    converter.optimizations = [tf.lite.Optimize.DEFAULT]
    if quantize == "float16":
        converter.target_spec.supported_types = [tf.float16]
    elif quantize == "int8":
        def rep_gen():
            for images, _ in val_ds.take(40):
                normed = (tf.cast(images, tf.float32) - 127.5) / 127.5
                yield [normed]

        converter.representative_dataset = rep_gen
        converter.target_spec.supported_ops = [tf.lite.OpsSet.TFLITE_BUILTINS_INT8]
        converter.inference_input_type = tf.float32
        converter.inference_output_type = tf.float32

    return converter.convert()


def evaluate_tflite_top1_top3(
    tflite_bytes: bytes,
    val_ds: tf.data.Dataset,
    class_names: List[str],
    temperature: float,
) -> None:
    interpreter = tf.lite.Interpreter(model_content=tflite_bytes)
    interpreter.allocate_tensors()
    in_idx = interpreter.get_input_details()[0]["index"]
    out_idx = interpreter.get_output_details()[0]["index"]

    per_class_total = {c: 0 for c in class_names}
    per_class_top1 = {c: 0 for c in class_names}
    per_class_top3 = {c: 0 for c in class_names}

    for images, labels in val_ds:
        arr = ((images.numpy().astype(np.float32) - 127.5) / 127.5)
        for i in range(arr.shape[0]):
            interpreter.set_tensor(in_idx, arr[i : i + 1])
            interpreter.invoke()
            logits = interpreter.get_tensor(out_idx)[0]
            probs = tf.nn.softmax(logits / temperature).numpy()
            top3_idx = np.argsort(probs)[::-1][:3]
            gt = int(labels[i].numpy())
            cls_name = class_names[gt]
            per_class_total[cls_name] += 1
            if top3_idx[0] == gt:
                per_class_top1[cls_name] += 1
            if gt in top3_idx:
                per_class_top3[cls_name] += 1

    print("\n--- Validation Per-Class Accuracy (LiteRT Quantized) ---")
    total_all = sum(per_class_total.values())
    top1_all = sum(per_class_top1.values())
    top3_all = sum(per_class_top3.values())
    for c in class_names:
        n = per_class_total[c]
        if n == 0:
            continue
        print(f"  {c:32s} n={n:4d}  top1={per_class_top1[c]/n:.3f}  top3={per_class_top3[c]/n:.3f}")
    if total_all > 0:
        print(f"OVERALL n={total_all}  top1={top1_all/total_all:.3f}  top3={top3_all/total_all:.3f}")


def main() -> None:
    parser = argparse.ArgumentParser(description="Train & export LiteRT crop-disease classifier")
    parser.add_argument("--data-dir", required=True, type=Path, help="Dataset dir with train/ & val/")
    parser.add_argument("--output-dir", default=Path("app/src/main/assets"), type=Path)
    parser.add_argument("--labels-template", default=Path("app/src/main/assets/crop_disease_labels.json"), type=Path)
    parser.add_argument("--backbone", choices=["mobilenet_v3_small", "efficientnet_lite0"], default="mobilenet_v3_small")
    parser.add_argument("--quantize", choices=["float16", "int8", "dynamic"], default="float16")
    parser.add_argument("--epochs", type=int, default=12)
    parser.add_argument("--fine-tune-epochs", type=int, default=6)
    parser.add_argument("--batch-size", type=int, default=32)
    args = parser.parse_args()

    template = load_label_template(args.labels_template)
    img_size = int(template.get("inputSize", 224))
    existing_classes = template.get("classes", [])
    if existing_classes:
        class_names = [c["guideId"] for c in sorted(existing_classes, key=lambda x: x["index"])]
    else:
        class_names = sorted([p.name for p in (args.data_dir / "train").iterdir() if p.is_dir()])

    train_ds, val_ds = build_datasets(args.data_dir, class_names, img_size, args.batch_size)
    model = build_model(len(class_names), img_size, args.backbone)
    model.compile(
        optimizer=tf.keras.optimizers.Adam(1e-3),
        loss=tf.keras.losses.SparseCategoricalCrossentropy(from_logits=True),
        metrics=["accuracy"],
    )
    model.fit(train_ds, validation_data=val_ds, epochs=args.epochs)

    # Unfreeze top backbone layers for field-lighting fine-tuning
    model.trainable = True
    model.compile(
        optimizer=tf.keras.optimizers.Adam(1e-4),
        loss=tf.keras.losses.SparseCategoricalCrossentropy(from_logits=True),
        metrics=["accuracy"],
    )
    model.fit(train_ds, validation_data=val_ds, epochs=args.fine_tune_epochs)

    # Collect validation logits and fit temperature scaling
    all_logits, all_labels = [], []
    for images, labels in val_ds:
        all_logits.append(model.predict(images, verbose=0))
        all_labels.append(labels.numpy())
    val_logits = np.concatenate(all_logits, axis=0)
    val_labels = np.concatenate(all_labels, axis=0)
    temperature = optimize_temperature(val_logits, val_labels)
    print(f"Fitted validation temperature T = {temperature:.4f}")

    tflite_bytes = convert_to_litert_bytes(model, args.quantize, val_ds)
    size_mb = len(tflite_bytes) / (1024.0 * 1024.0)
    if size_mb > 10.0:
        raise RuntimeError(f"Exported model {size_mb:.2f} MB exceeds 10 MB bundle limit!")

    args.output_dir.mkdir(parents=True, exist_ok=True)
    model_path = args.output_dir / template.get("modelAsset", "crop_disease_classifier.tflite")
    model_path.write_bytes(tflite_bytes)
    print(f"Saved quantized LiteRT model ({size_mb:.2f} MB) -> {model_path}")

    template["temperature"] = round(temperature, 4)
    labels_out = args.output_dir / "crop_disease_labels.json"
    labels_out.write_text(json.dumps(template, ensure_ascii=False, indent=2) + "\n", encoding="utf-8")
    print(f"Updated calibrated labels metadata -> {labels_out}")

    evaluate_tflite_top1_top3(tflite_bytes, val_ds, class_names, temperature)


if __name__ == "__main__":
    main()
