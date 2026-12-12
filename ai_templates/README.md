# Firebase AI Logic Server Prompt Templates

Upload these `.prompt` templates into **Firebase Console -> AI Services -> AI Logic -> Prompt templates** using the exact template IDs configured in `RemoteConfigRepository`:

| File | Template ID | Remote Config Key |
| :--- | :--- | :--- |
| `crop_diagnosis_v2.prompt` | `crop_diagnosis_v2` | `ai_template_diagnosis` |
| `before_after_comparison_v2.prompt` | `before_after_comparison_v2` | `ai_template_comparison` |
| `agronomist_followup_v2.prompt` | `agronomist_followup_v2` | `ai_template_followup` |
| `scan_translation_v2.prompt` | `scan_translation_v2` | `ai_template_translation` |

### Phased Rollout & Hardening Procedure
1. Create and publish each template ID in **Firebase Console -> AI Services -> AI Logic -> Prompt templates** using the `.prompt` files above.
2. Verify each template in the Firebase Console tester UI (including sample inputs for `catalogReferences`, `allowedProducts`, and `imageBase64`).
3. Ship the app build with `ai_use_templates = false` by default so client-side prompts remain active while versions adopt the updated schema.
4. Wait for target user adoption (e.g., > 90% active devices on the current build) and enable `ai_use_templates = true` gradually in Firebase Remote Config (canary % -> 100%).
5. Monitor failures/latencies in Analytics & Crashlytics; once stable, enforce template-only mode (by moving off legacy client model access or gating client calls in Firebase AI Logic) and enable **App Check Replay Protection** (matching `useLimitedUseAppCheckTokens = true` already configured in the app).

### Android SDK Preview Scope Note
- Structured JSON and streaming chat run cleanly through `Firebase.ai(...).templateGenerativeModel()` when templates accept the declared `input.schema` variables (including `imageBase64`, `beforeImageBase64`, and `afterImageBase64`).
- Because Firebase AI Logic Server Prompt Templates are in Public Preview and some client/region rollouts require publishing templates manually in the Console, the direct client-side `generativeModel` path remains retained behind `ai_use_templates` as an automatic primary/fallback safety net.
