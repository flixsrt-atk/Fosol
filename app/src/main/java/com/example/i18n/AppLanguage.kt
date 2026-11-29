package com.example.i18n

enum class AppLanguage(val code: String, val toggleLabel: String) {
    BANGLA("bn", "বাংলা"),
    ENGLISH("en", "English");

    companion object {
        fun fromCode(code: String?): AppLanguage =
            entries.firstOrNull { it.code == code } ?: BANGLA
    }
}

interface UiStrings {
    val appTitle: String
    val appSubtitle: String
    val languagePillBn: String
    val languagePillEn: String
    // Auth
    val authHeadline: String
    val authSubhead: String
    val authFeature1: String
    val authFeature2: String
    val authFeature3: String
    val signInWithGoogle: String
    val signingIn: String
    val signOut: String
    val signOutConfirmTitle: String
    val signOutConfirmBody: String
    val cancel: String
    val confirm: String
    // Bottom Navigation
    val navHome: String
    val navScan: String
    val navHistory: String
    val navFarmsAndGuide: String
    // Network & Sync
    val networkOnlineBadge: String
    val networkOfflineBadge: String
    val statusBarOfflineMsg: String
    val pendingSyncBannerTitle: String
    val pendingSyncBannerSub: String
    val pendingSyncInProgress: String
    val pendingSyncNowButton: String
    val pendingSyncSuccessMsg: String
    // Home Screen
    val homeGreeting: String
    val homeFarmerFallback: String
    val homeHeroTitle: String
    val homeHeroSubtitle: String
    val homeScanCta: String
    val homeQuickCropsTitle: String
    val homeStatsScans: String
    val homeStatsFarms: String
    val homeStatsHealthy: String
    val homeRecentTitle: String
    val homeSeeAll: String
    val homeNoRecentTitle: String
    val homeNoRecentDesc: String
    // Crops
    val cropAuto: String
    val cropRice: String
    val cropWheat: String
    val cropPotato: String
    val cropChili: String
    val cropVegetables: String
    val cropJute: String
    val cropMango: String
    val cropBanana: String
    val cropFlower: String
    val cropOther: String
    val cropTipAuto: String
    val cropTipRice: String
    val cropTipWheat: String
    val cropTipPotato: String
    val cropTipChili: String
    val cropTipVegetables: String
    val cropTipJute: String
    val cropTipMango: String
    val cropTipBanana: String
    val cropTipFlower: String
    val cropTipOther: String
    // Scan Screen & AI Lens Mode
    val scanHeaderTitle: String
    val scanModeAutoLens: String
    val scanModeSelectCrop: String
    val scanAutoLensCardTitle: String
    val scanAutoLensCardDesc: String
    val scanAutoLensOfflineTitle: String
    val scanAutoLensOfflineDesc: String
    val scanAutoLensSwitchManualBtn: String
    val scanAutoAnalyzeButton: String
    val scanStep1Crop: String
    val scanVarietyLabel: String
    val scanVarietyAutoDetect: String
    val scanExtraInfoToggle: String
    val scanCustomVarietyLabel: String
    val scanCustomVarietyHint: String
    val scanFarmerNotesLabel: String
    val scanFarmerNotesHint: String
    val scanStep2Farm: String
    val scanNoFarmSelected: String
    val scanStep3Photo: String
    val scanTakePhoto: String
    val scanPickGallery: String
    val scanChangePhoto: String
    val scanAnalyzeButton: String
    val scanAnalyzeOfflineButton: String
    val scanOfflineNotice: String
    val scanAnalyzingTitle: String
    val scanAnalyzingSubtitle: String
    val scanPhotoPlaceholder: String
    val scanRetry: String
    val scanSavedBadge: String
    val scanNewScan: String
    // Voice Input
    val voiceInputContentDesc: String
    val voiceDialogPrompt: String
    val voiceOfflineFallbackTip: String
    // Offline Preliminary Analysis
    val offlineTriageTitle: String
    val offlineTriageSubtitle: String
    val offlineQueuedBadge: String
    val offlineHealthyLikelyBadge: String
    val offlineAutoSwitchHint: String
    val offlineMetricsTitle: String
    val offlineMetricGreen: String
    val offlineMetricYellow: String
    val offlineMetricDark: String
    val offlineMetricWhite: String
    val offlineLowLightHint: String
    val offlineSymptomFilterLabel: String
    val symptomDarkSpots: String
    val symptomYellowing: String
    val symptomWhiteMold: String
    val symptomLeafCurl: String
    val offlineMatchedGuidesTitle: String
    val offlineWillAutoSyncNote: String
    val offlineConfidenceFmt: String
    val offlineMetricCurl: String
    val offlineMetricWilting: String
    val offlinePrimaryMatchTitle: String
    val offlineAlternativeMatchesTitle: String
    val offlineImmediateActionsLabel: String
    val offlinePossibleCauseLabel: String
    val offlineAlsoPossibleFmt: String
    val offlineLowConfidenceBanner: String
    val offlineQuestionnaireTitle: String
    val offlineQuestionnaireSubtitle: String
    val offlineQuestionYellowing: String
    val offlineQuestionDarkSpots: String
    val offlineQuestionLeafCurl: String
    val offlineQuestionWhiteCoating: String
    val offlineQuestionWilting: String
    val offlineAnswerYes: String
    val offlineAnswerNo: String
    val offlineAnswerUnsure: String
    val offlineSetReminderBtn: String
    val offlineAutoDetectedCropFmt: String
    val offlineDetectedCropApplyBtn: String
    // Diagnosis Result
    val resultPlantOverviewTitle: String
    val resultConfidence: String
    val resultStatusHealthy: String
    val resultStatusMild: String
    val resultStatusSevere: String
    val resultSymptomsTitle: String
    val resultActionsTitle: String
    val resultPreventionTitle: String
    val resultAgronomistTitle: String
    val resultAgronomistDefault: String
    val resultDisclaimer: String
    val resultAskFollowUpTitle: String
    val resultAskPlaceholder: String
    val resultSendQuestion: String
    val resultQuickQ1: String
    val resultQuickQ2: String
    // History Screen
    val historyTitle: String
    val historyFilterAll: String
    val historyFilterReminders: String
    val historyActiveReminderBadgeFmt: String
    val historyEmptyTitle: String
    val historyEmptySubtitle: String
    val historyStartScanBtn: String
    val historyDeleteConfirmTitle: String
    val historyDeleteConfirmBody: String
    val delete: String
    val close: String
    // Farms & Guide Screen
    val tabMyFarms: String
    val tabDiseaseGuide: String
    val farmAddButton: String
    val farmEmptyTitle: String
    val farmEmptySubtitle: String
    val farmDialogAddTitle: String
    val farmDialogEditTitle: String
    val farmNameLabel: String
    val farmNameHint: String
    val farmLocationLabel: String
    val farmLocationHint: String
    val farmCropLabel: String
    val farmPlotsLabel: String
    val farmNotesLabel: String
    val farmSaveButton: String
    val farmPlotsUnit: String
    val farmNameRequiredError: String
    val guideSubtitle: String
    val guideSearchPlaceholder: String
    val guideFilterAllCrops: String
    val guideNoMatches: String
    val guideSymptomsLabel: String
    val guideControlLabel: String
    // Saved Photo, Sync Notifications & Nearby Agro Analysis
    val scanPhotoSavedServerBadge: String
    val notificationChannelName: String
    val notificationChannelDesc: String
    val notificationSingleTitle: String
    val notificationMultiTitle: String
    val notificationTapToView: String
    val enableSyncAlertsButton: String
    val syncAlertsActiveBadge: String
    val locationStepTitle: String
    val locationActiveLabel: String
    val locationPermissionPrompt: String
    val locationPermissionEnableBtn: String
    val locationPermissionFallbackHint: String
    val nearbyCardTitle: String
    val nearbyLocationAreaLabel: String
    val nearbyAdvisoryLabel: String
    val nearbyAgroSupplyTitle: String
    val nearbyAgroNoneMapped: String
    val nearbyFindAgroMapsBtn: String
    val nearbyFindDaeMapsBtn: String
    val openInMapsLabel: String
    // Treatment Tracking, Follow-Up Comparison & Care Reminders
    val actionSetCareReminder: String
    val actionMarkTreated: String
    val treatmentStartedBadgeFmt: String
    val treatmentStartedSuccessMsg: String
    val beforeAfterTitle: String
    val beforeAfterModeActual: String
    val beforeAfterModeExpected: String
    val recoveryProbabilityLabel: String
    val beforeLabel: String
    val afterFollowUpLabel: String
    val beforeAfterAddPhotoBtn: String
    val beforeAfterAddAfterHint: String
    val beforeAfterRemovePhotoBtn: String
    val beforeAfterChooseSourceTitle: String
    val beforeAfterComparingLabel: String
    val beforeAfterDifferencesTitle: String
    val beforeAfterExpectedUnavailableSpark: String
    val beforeAfterOfflineCompareHint: String
    val beforeAfterNoOriginalHint: String
    val beforeAfterLoadError: String
    val takeFollowUpScanBtn: String
    val noFollowUpYetDesc: String
    val followUpBannerTitle: String
    val followUpBannerDescFmt: String
    val followUpBannerClear: String
    val tapToViewFollowUpHint: String
    val reminderDialogTitle: String
    val reminderQuickPresetsLabel: String
    val reminderPresetTomorrowMorning: String
    val reminderPresetIn3Days: String
    val reminderPresetIn1Week: String
    val reminderDateLabel: String
    val reminderTimeLabel: String
    val reminderRepeatLabel: String
    val reminderRepeatOnce: String
    val reminderRepeatDaily: String
    val reminderRepeatEvery3Days: String
    val reminderRepeatWeekly: String
    val reminderRepeatCustom: String
    val reminderRepeatCustomFmt: String
    val reminderCustomDaysLabel: String
    val reminderNoteLabel: String
    val reminderNoteHint: String
    val reminderSaveButton: String
    val reminderFutureError: String
    val reminderCustomDaysError: String
    val reminderScheduledMsg: String
    val reminderDoneMsg: String
    val reminderSnoozedMsg: String
    val reminderDeletedMsg: String
    val homeRemindersTitle: String
    val homeRemindersAddBtn: String
    val homeRemindersEmptyTitle: String
    val homeRemindersEmptyDesc: String
    val reminderPickerDialogTitle: String
    val reminderPickerGeneralCare: String
    val reminderPickerGeneralCrop: String
    val nearbyCachedOfflineTitle: String
    val nearbyCachedAtFmt: String
    val nearbyCachedEmptyDesc: String
    val reminderSnoozedBadge: String
    val reminderDueNowBadge: String
    val reminderActionDone: String
    val reminderActionSnooze: String
    val reminderExactAlarmPrompt: String
    val reminderExactAlarmEnableBtn: String
    val reminderNotifChannelName: String
    val reminderNotifChannelDesc: String
    val reminderNotifTitleFmt: String
    val reminderNotifDefaultBodyFmt: String
    // Generic
    val loading: String
    val errorGeneric: String
    val cameraUnavailable: String
}

fun stringsFor(language: AppLanguage): UiStrings = when (language) {
    AppLanguage.BANGLA -> BanglaUiStrings
    AppLanguage.ENGLISH -> EnglishUiStrings
}

private object BanglaUiStrings : UiStrings {
    override val appTitle = "সুস্থ ফসল"
    override val appSubtitle = "স্মার্ট ফসল ও রোগ পরামর্শ"
    override val languagePillBn = "বাংলা"
    override val languagePillEn = "EN"
    override val authHeadline = "আপনার ফসলের রোগ চিনুন কয়েক সেকেন্ডেই"
    override val authSubhead = "পাতা, ফুল, ফল বা ফসলের ছবি তুলুন — সহজ বাংলায় পরিচিতি, রোগের কারণ ও তাৎক্ষণিক পরামর্শ পান।"
    override val authFeature1 = "কিছু না বেছেই এআই লেন্স দিয়ে যেকোনো ফসল, ফল বা ফুল শনাক্ত (অনলাইন)"
    override val authFeature2 = "অফলাইনে ফসলভিত্তিক BARI/BRRI প্রাথমিক যাচাই ও ২৮+ রোগের গাইড"
    override val authFeature3 = "বাংলা ও ইংরেজি ভয়েস ইনপুট এবং অফলাইন অটো-সিঙ্ক সুবিধা"
    override val signInWithGoogle = "Google দিয়ে শুরু করুন"
    override val signingIn = "প্রবেশ করা হচ্ছে..."
    override val signOut = "লগ আউট"
    override val signOutConfirmTitle = "লগ আউট করবেন?"
    override val signOutConfirmBody = "আবার ব্যবহার করতে আপনার Google অ্যাকাউন্ট দিয়ে প্রবেশ করতে হবে।"
    override val cancel = "বাতিল"
    override val confirm = "হ্যাঁ, লগ আউট"
    override val navHome = "হোম"
    override val navScan = "পরীক্ষা"
    override val navHistory = "ইতিহাস"
    override val navFarmsAndGuide = "খামার ও গাইড"
    override val networkOnlineBadge = "অনলাইন"
    override val networkOfflineBadge = "অফলাইন"
    override val statusBarOfflineMsg = "আপনি অফলাইনে আছেন — প্রাথমিক এআই রোগ নির্ণয় সক্রিয়। ইন্টারনেট ফিরলে পূর্ণ বিশ্লেষণ সিঙ্ক হবে।"
    override val pendingSyncBannerTitle = "%dটি ছবি অনলাইনের অপেক্ষায়"
    override val pendingSyncBannerSub = "ইন্টারনেট পেলেই স্বয়ংক্রিয়ভাবে এআই পরীক্ষা হয়ে ইতিহাসে জমা হবে।"
    override val pendingSyncInProgress = "জমা থাকা ছবি স্বয়ংক্রিয়ভাবে পরীক্ষা হচ্ছে..."
    override val pendingSyncNowButton = "এখনই সিঙ্ক"
    override val pendingSyncSuccessMsg = "জমা থাকা %dটি ছবির এআই পরীক্ষা সম্পন্ন ও সংরক্ষিত হয়েছে।"
    override val homeGreeting = "স্বাগতম,"
    override val homeFarmerFallback = "কৃষক বন্ধু"
    override val homeHeroTitle = "ফসল, ফল বা ফুল — ছবি তুলে এখনই জানুন"
    override val homeHeroSubtitle = "অনলাইনে কিছুই বেছে না দিয়ে এআই লেন্স দিয়ে যেকোনো গাছ/ফুল চিনুন, আর অফলাইনে ফসলভিত্তিক গাইড পান।"
    override val homeScanCta = "ছবি তুলে রোগ ও তথ্য দেখুন"
    override val homeQuickCropsTitle = "দ্রুত ফসল বেছে নিন"
    override val homeStatsScans = "মোট পরীক্ষা"
    override val homeStatsFarms = "আমার খামার"
    override val homeStatsHealthy = "সুস্থ ফসল"
    override val homeRecentTitle = "সাম্প্রতিক পরীক্ষা"
    override val homeSeeAll = "সব দেখুন"
    override val homeNoRecentTitle = "এখনো কোনো পরীক্ষা করা হয়নি"
    override val homeNoRecentDesc = "শুরু করতে উপরের \"ছবি তুলে রোগ ও তথ্য দেখুন\" বোতামে চাপ দিন।"
    override val cropAuto = "স্বয়ংক্রিয় (AI লেন্স)"
    override val cropRice = "ধান"
    override val cropWheat = "গম"
    override val cropPotato = "আলু"
    override val cropChili = "মরিচ"
    override val cropVegetables = "শাকসবজি"
    override val cropJute = "পাট ও সরিষা"
    override val cropMango = "আম ও লিচু"
    override val cropBanana = "কলা ও পেঁপে"
    override val cropFlower = "ফুল ও বাগান"
    override val cropOther = "অন্যান্য ফসল"
    override val cropTipAuto = "AI লেন্স: ফসল, ফল, সবজি বা যেকোনো অচেনা ফুলের ছবি দিন — নাম, উৎপত্তি ও রোগ আপনাআপনি শনাক্ত হবে (অনলাইন)।"
    override val cropTipRice = "টিপস: ধানের আক্রান্ত পাতা বা শীষ দিনের আলোতে কাছ থেকে তুলুন।"
    override val cropTipWheat = "টিপস: গমের শীষ বা পাতার দাগযুক্ত অংশ স্পষ্টভাবে মাঝখানে রেখে তুলুন।"
    override val cropTipPotato = "টিপস: আলু গাছের পাতার উপরের ও নিচের দাগ ভালোভাবে ফ্রেমে রাখুন।"
    override val cropTipChili = "টিপস: মরিচের কোঁকড়ানো পাতা বা পচা মরিচ পরিষ্কার আলোতে কাছ থেকে তুলুন।"
    override val cropTipVegetables = "টিপস: টমেটো, বেগুন, লাউ বা শসার আক্রান্ত পাতা ও ফলের ছবি তুলুন।"
    override val cropTipJute = "টিপস: পাটের কাণ্ড বা সরিষা পাতার কালচে দাগ স্পষ্টভাবে ফ্রেমে ধরুন।"
    override val cropTipMango = "টিপস: আমের কচি পাতা, মুকুল বা ফলের কালো দাগ ভালোভাবে দেখান।"
    override val cropTipBanana = "টিপস: কলা বা পেঁপের পাতার রেখা ও দাগযুক্ত অংশ প্রাকৃতিক আলোতে তুলুন।"
    override val cropTipFlower = "টিপস: ফুলের পাপড়ি, পাতা ও কুঁড়ি পরিষ্কার আলোতে ফ্রেমে রাখুন।"
    override val cropTipOther = "টিপস: ভুট্টা, ডাল বা যেকোনো স্থানীয় ফসলের আক্রান্ত অংশ স্পষ্টভাবে তুলুন।"
    override val scanHeaderTitle = "স্মার্ট ফসল ও উদ্ভিদ পরীক্ষা"
    override val scanModeAutoLens = "স্বয়ংক্রিয় (AI লেন্স)"
    override val scanModeSelectCrop = "ফসল বেছে নিন"
    override val scanAutoLensCardTitle = "Google লেন্সের মতো স্বয়ংক্রিয় শনাক্তকরণ (অনলাইন)"
    override val scanAutoLensCardDesc = "ফসল, ফল বা ফুল আলাদাভাবে বাছতে হবে না — শুধু ছবি দিন। এআই উদ্ভিদের নাম, উৎপত্তি/তথ্য, জাত এবং রোগ নির্ণয় করে দেবে।"
    override val scanAutoLensOfflineTitle = "অটো শনাক্তকরণ (AI লেন্স) শুধু অনলাইনে কাজ করে"
    override val scanAutoLensOfflineDesc = "অফলাইনে অচেনা ফুল বা ফসল শনাক্ত করতে চাইলে ছবিটি জমা রাখুন (অনলাইনে এলেই অটো পরীক্ষা হবে), অথবা এখনই \"ফসল বেছে নিন\" ট্যাবে যান।"
    override val scanAutoLensSwitchManualBtn = "অফলাইন গাইডের জন্য ফসল বাছুন"
    override val scanAutoAnalyzeButton = "স্বয়ংক্রিয় শনাক্ত ও পরীক্ষা করুন"
    override val scanStep1Crop = "১. ফসল বেছে নিন"
    override val scanVarietyLabel = "জাত বা ধরন (ঐচ্ছিক — না জানলে অটো রাখুন)"
    override val scanVarietyAutoDetect = "স্বয়ংক্রিয় শনাক্ত (AI)"
    override val scanExtraInfoToggle = "বাড়তি তথ্য দিন — কথা বলে বা লিখে (জাত / জমির অবস্থা)"
    override val scanCustomVarietyLabel = "নির্দিষ্ট জাত লিখুন বা বলুন (যেমন: ব্রি ধান-২৮)"
    override val scanCustomVarietyHint = "না লিখলে এআই ছবি দেখে জাত অনুমান করবে"
    override val scanFarmerNotesLabel = "জমি ও লক্ষণের বাড়তি তথ্য (ঐচ্ছিক)"
    override val scanFarmerNotesHint = "মাইক চেপে বাংলা বা ইংরেজিতে বলুন বা লিখুন..."
    override val scanStep2Farm = "২. খামার নির্বাচন (ঐচ্ছিক)"
    override val scanNoFarmSelected = "কোনো খামার বাছা হয়নি"
    override val scanStep3Photo = "৩. পরিষ্কার ছবি দিন"
    override val scanTakePhoto = "ক্যামেরা দিয়ে তুলুন"
    override val scanPickGallery = "গ্যালারি থেকে নিন"
    override val scanChangePhoto = "অন্য ছবি দিন"
    override val scanAnalyzeButton = "রোগ ও তথ্য শনাক্ত করুন"
    override val scanAnalyzeOfflineButton = "অফলাইন প্রাথমিক যাচাই ও জমা দিন"
    override val scanOfflineNotice = "আপনি এখন অফলাইনে আছেন। নির্বাচিত ফসলের রঙ বিশ্লেষণ করে সংশ্লিষ্ট BARI/BRRI গাইড দেখানো হবে এবং অনলাইনে এলেই অটো এআই রিপোর্ট হবে।"
    override val scanAnalyzingTitle = "ছবি পরীক্ষা করা হচ্ছে..."
    override val scanAnalyzingSubtitle = "উদ্ভিদের নাম, উৎপত্তি ও রোগের পরামর্শ তৈরি হচ্ছে, অনুগ্রহ করে অপেক্ষা করুন।"
    override val scanPhotoPlaceholder = "ভালো ফলাফলের জন্য দিনের আলোতে পাতা, ফল, শীষ বা ফুলের পরিষ্কার ছবি তুলুন"
    override val scanRetry = "আবার চেষ্টা করুন"
    override val scanSavedBadge = "ইতিহাসে সংরক্ষিত হয়েছে"
    override val scanNewScan = "নতুন ছবি পরীক্ষা করুন"
    override val voiceInputContentDesc = "ভয়েস ইনপুট (বাংলা / ইংরেজি)"
    override val voiceDialogPrompt = "বাংলা বা ইংরেজিতে স্পষ্টভাবে বলুন..."
    override val voiceOfflineFallbackTip = "অফলাইন ভয়েস প্যাক না থাকলে কীবোর্ডের মাইক (Gboard 🎙) চাপুন বা এখানে টাইপ করুন।"
    override val offlineTriageTitle = "অফলাইন প্রাথমিক যাচাই"
    override val offlineTriageSubtitle = "ছবির রঙ ও পাতার অবস্থা বিশ্লেষণ করে নির্বাচিত ফসলের BARI/BRRI গাইড দেখানো হচ্ছে"
    override val offlineQueuedBadge = "ছবিটি অটো-সিঙ্কের জন্য জমা হয়েছে (ইন্টারনেট পেলেই সম্পূর্ণ এআই ফলাফল পাবেন)"
    override val offlineHealthyLikelyBadge = "প্রাথমিক রঙে সুস্থ সবুজ অংশ বেশি দেখা যাচ্ছে"
    override val offlineAutoSwitchHint = "অজানা ফসল বা ফুল শনাক্তের জন্য অনলাইনে এলে অটো-সিঙ্ক হবে; অফলাইনে তাৎক্ষণিক গাইড পেতে উপরে \"ফসল বেছে নিন\" ব্যবহার করুন।"
    override val offlineMetricsTitle = "ছবির দৃশ্যমান রঙ বিশ্লেষণ"
    override val offlineMetricGreen = "সুস্থ সবুজ অংশ"
    override val offlineMetricYellow = "হলদে ভাব"
    override val offlineMetricDark = "বাদামি/কালো দাগ"
    override val offlineMetricWhite = "সাদা পাউডার/ছোপ"
    override val offlineLowLightHint = "সতর্কতা: ছবিটি বেশ অন্ধকার মনে হচ্ছে। পরিষ্কার দিনের আলোতে ছবি তুললে আরও ভালো ফল পাওয়া যাবে।"
    override val offlineSymptomFilterLabel = "আপনার ফসলে কোন লক্ষণ বেশি দেখা যাচ্ছে? (সঠিক গাইড পেতে বেছে নিন)"
    override val symptomDarkSpots = "কালো/বাদামি দাগ"
    override val symptomYellowing = "পাতা হলুদ হওয়া"
    override val symptomWhiteMold = "সাদা গুঁড়ো/ছত্রাক"
    override val symptomLeafCurl = "পাতা কোঁকড়ানো"
    override val offlineMatchedGuidesTitle = "সংশ্লিষ্ট ফসলের সম্ভাব্য রোগ ও করণীয় (অফলাইন গাইড)"
    override val offlineWillAutoSyncNote = "ইন্টারনেট সংযোগ চালু হলেই এই ছবিটি স্বয়ংক্রিয়ভাবে এআই সার্ভারে গিয়ে চূড়ান্ত রিপোর্ট ইতিহাসে সেভ হবে।"
    override val offlineConfidenceFmt = "সম্ভাব্যতা: %d%%"
    override val offlineMetricCurl = "পাতা কোঁকড়ানো ঝুঁকি"
    override val offlineMetricWilting = "নেতিয়ে পড়া / ম্লান ভাব"
    override val offlinePrimaryMatchTitle = "প্রাথমিক অফলাইন রোগ শনাক্তকরণ"
    override val offlineAlternativeMatchesTitle = "অন্যান্য সম্ভাব্য রোগ (বিকল্প)"
    override val offlineImmediateActionsLabel = "তাৎক্ষণিক করণীয়:"
    override val offlinePossibleCauseLabel = "সম্ভাব্য কারণ"
    override val offlineAlsoPossibleFmt = "আরও সম্ভাব্য: %s"
    override val offlineLowConfidenceBanner = "অনিশ্চিত ফলাফল (নিশ্চয়তা কম) — নিশ্চিত হতে নিচের কয়েকটি সহজ প্রশ্নের উত্তর দিন"
    override val offlineQuestionnaireTitle = "নিশ্চিত হতে কয়েকটি সহজ প্রশ্নের উত্তর দিন"
    override val offlineQuestionnaireSubtitle = "অফলাইন অনুমানের নিশ্চয়তা ৪৫% এর নিচে — লক্ষণ যাচাই করলে সঠিক একটি রোগ নির্ণয় হবে।"
    override val offlineQuestionYellowing = "পাতা কি হলুদ হয়ে যাচ্ছে?"
    override val offlineQuestionDarkSpots = "পাতায় বা ফলে কি বাদামি বা কালো দাগ আছে?"
    override val offlineQuestionLeafCurl = "কচি পাতা কি কুঁকড়ে বা মুচড়ে গেছে?"
    override val offlineQuestionWhiteCoating = "পাতার নিচে বা ওপরে কি সাদা গুঁড়ো বা ছত্রাক দেখা যাচ্ছে?"
    override val offlineQuestionWilting = "গাছ বা ডগা কি হঠাৎ নেতিয়ে পড়ছে?"
    override val offlineAnswerYes = "হ্যাঁ"
    override val offlineAnswerNo = "না"
    override val offlineAnswerUnsure = "নিশ্চিত নই"
    override val offlineSetReminderBtn = "যত্নের রিমাইন্ডার সেট করুন"
    override val offlineAutoDetectedCropFmt = "অফলাইন অনুমান: %s"
    override val offlineDetectedCropApplyBtn = "এই ফসল বেছে গাইড দেখুন"
    override val resultPlantOverviewTitle = "উদ্ভিদ / ফুলের পরিচিতি ও উৎপত্তি"
    override val resultConfidence = "নিশ্চয়তা"
    override val resultStatusHealthy = "সুস্থ"
    override val resultStatusMild = "সতর্কতা (হালকা)"
    override val resultStatusSevere = "জরুরি চিকিৎসা"
    override val resultSymptomsTitle = "দৃশ্যমান লক্ষণ"
    override val resultActionsTitle = "তাৎক্ষণিক করণীয়"
    override val resultPreventionTitle = "ভবিষ্যতে প্রতিরোধের উপায়"
    override val resultAgronomistTitle = "কখন কৃষি কর্মকর্তার পরামর্শ নেবেন"
    override val resultAgronomistDefault = "রোগ দ্রুত ছড়ালে নিকটস্থ উপজেলা কৃষি অফিসে পাতার নমুনা দেখান।"
    override val resultDisclaimer = "সতর্কতা: এটি একটি প্রাথমিক সহায়ক পরামর্শ। চূড়ান্ত বালাইনাশক ব্যবহারের আগে স্থানীয় কৃষি কর্মকর্তার পরামর্শ নিন।"
    override val resultAskFollowUpTitle = "আরও কিছু জানতে চান?"
    override val resultAskPlaceholder = "যেমন: কখন স্প্রে করব বা জৈব উপায় কী?"
    override val resultSendQuestion = "জিজ্ঞাসা করুন"
    override val resultQuickQ1 = "জৈব পদ্ধতিতে কীভাবে চিকিৎসা করব?"
    override val resultQuickQ2 = "পাশের গাছে ছড়ানো কীভাবে আটকাব?"
    override val historyTitle = "পরীক্ষার ইতিহাস"
    override val historyFilterAll = "সবগুলো"
    override val historyFilterReminders = "রিমাইন্ডার"
    override val historyActiveReminderBadgeFmt = "রিমাইন্ডার: %s"
    override val historyEmptyTitle = "কোনো পরীক্ষার রেকর্ড নেই"
    override val historyEmptySubtitle = "ফসল বা ফুলের ছবি পরীক্ষা করলে ফলাফল ও পরামর্শ এখানে জমা থাকবে (অফলাইনেও দেখা যায়)।"
    override val historyStartScanBtn = "প্রথম পরীক্ষা করুন"
    override val historyDeleteConfirmTitle = "রেকর্ড মুছে ফেলবেন?"
    override val historyDeleteConfirmBody = "এই পরীক্ষার তথ্য স্থায়ীভাবে মুছে যাবে।"
    override val delete = "মুছুন"
    override val close = "বন্ধ করুন"
    override val tabMyFarms = "আমার খামার"
    override val tabDiseaseGuide = "রোগ পরিচিতি"
    override val farmAddButton = "নতুন খামার যোগ করুন"
    override val farmEmptyTitle = "এখনো কোনো খামার যোগ করা হয়নি"
    override val farmEmptySubtitle = "আপনার জমি বা বাগান যোগ করলে পরীক্ষার সাথে মিলিয়ে হিসাব রাখা সহজ হবে।"
    override val farmDialogAddTitle = "নতুন খামার যোগ করুন"
    override val farmDialogEditTitle = "খামারের তথ্য পরিবর্তন"
    override val farmNameLabel = "খামার বা জমির নাম"
    override val farmNameHint = "যেমন: উত্তর পাড়ার বোরো ধানের জমি"
    override val farmLocationLabel = "এলাকা / উপজেলা"
    override val farmLocationHint = "যেমন: মধুপুর, টাঙ্গাইল"
    override val farmCropLabel = "প্রধান ফসল"
    override val farmPlotsLabel = "প্লট / অংশের সংখ্যা"
    override val farmNotesLabel = "অতিরিক্ত তথ্য (ঐচ্ছিক)"
    override val farmSaveButton = "সংরক্ষণ করুন"
    override val farmPlotsUnit = "টি প্লট"
    override val farmNameRequiredError = "অনুগ্রহ করে খামারের নাম লিখুন।"
    override val guideSubtitle = "বাংলাদেশের প্রচলিত ২৮+ রোগের লক্ষণ ও পরিচর্যা (সম্পূর্ণ অফলাইন)"
    override val guideSearchPlaceholder = "বলুন বা লিখুন (যেমন: মরিচ, গমের মরিচা, ব্লাস্ট)..."
    override val guideFilterAllCrops = "সব ফসল"
    override val guideNoMatches = "এই অনুসন্ধানে কোনো রোগ পাওয়া যায়নি।"
    override val guideSymptomsLabel = "যেভাবে চিনবেন:"
    override val guideControlLabel = "করণীয় ও প্রতিরোধ:"
    override val scanPhotoSavedServerBadge = "ছবি সার্ভারে সংরক্ষিত আছে"
    override val notificationChannelName = "অফলাইন ছবি সিঙ্ক ও ফলাফল"
    override val notificationChannelDesc = "অফলাইনে জমা রাখা ছবি অনলাইনে গিয়ে এআই বিশ্লেষণ শেষ হলে নোটিফিকেশন পাঠায়।"
    override val notificationSingleTitle = "এআই পরীক্ষা সম্পন্ন • %s"
    override val notificationMultiTitle = "জমা থাকা %dটি ছবির ফলাফল প্রস্তুত"
    override val notificationTapToView = "বিস্তারিত ফলাফল, কীটনাশকের দোকান ও কৃষি অফিসের ঠিকানা দেখতে ট্যাপ করুন।"
    override val enableSyncAlertsButton = "অনলাইন সিঙ্ক অ্যালার্ট চালু করুন"
    override val syncAlertsActiveBadge = "অফলাইন থেকে অনলাইনে সিঙ্ক হলে নোটিফিকেশন পাবেন"
    override val locationStepTitle = "নিকটস্থ বিশ্লেষণ ও কীটনাশকের দোকান (GPS)"
    override val locationActiveLabel = "লোকেশন চালু — আশপাশের সমাধান, কৃষি দোকান ও কৃষি অফিস দেখানো হবে"
    override val locationPermissionPrompt = "লোকেশন চালু করলে আপনার এলাকার রোগ বিশ্লেষণ, কোথায় বালাইনাশক পাবেন ও নিকটস্থ কৃষি অফিস জানা যাবে।"
    override val locationPermissionEnableBtn = "লোকেশন চালু করুন"
    override val locationPermissionFallbackHint = "লোকেশন বন্ধ থাকলে নির্বাচিত খামারের এলাকা ব্যবহার করা হবে।"
    override val nearbyCardTitle = "এলাকাভিত্তিক সমাধান ও কীটনাশকের দোকান"
    override val nearbyLocationAreaLabel = "শনাক্তকৃত এলাকা"
    override val nearbyAdvisoryLabel = "কোথায় সমাধান ও বালাইনাশক পাবেন"
    override val nearbyAgroSupplyTitle = "নিকটস্থ কৃষি / কীটনাশক / বাজার ও কৃষি অফিস"
    override val nearbyAgroNoneMapped = "১২ কিমির মধ্যে ওপেন ম্যাপে কোনো কৃষি বা কীটনাশকের দোকানের তথ্য পাওয়া যায়নি — নিচের বাটনে Google Maps-এ খুঁজুন বা উপজেলা কৃষি অফিসে যোগাযোগ করুন।"
    override val nearbyFindAgroMapsBtn = "কাছের কীটনাশক ও কৃষি দোকান দেখুন"
    override val nearbyFindDaeMapsBtn = "উপজেলা কৃষি অফিস খুঁজুন"
    override val openInMapsLabel = "ম্যাপে দেখুন"
    override val actionSetCareReminder = "যত্নের রিমাইন্ডার"
    override val actionMarkTreated = "চিকিৎসা শুরু"
    override val treatmentStartedBadgeFmt = "চিকিৎসা শুরু: %s"
    override val treatmentStartedSuccessMsg = "চিকিৎসা শুরুর সময় সংরক্ষিত হয়েছে।"
    override val beforeAfterTitle = "আগের ও পরবর্তী অবস্থা (Before / After)"
    override val beforeAfterModeActual = "পরবর্তী ছবি (Actual)"
    override val beforeAfterModeExpected = "সম্ভাব্য উন্নতি (AI)"
    override val recoveryProbabilityLabel = "সুস্থ হওয়ার সম্ভাবনা"
    override val beforeLabel = "আগের (মূল)"
    override val afterFollowUpLabel = "পরবর্তী (After)"
    override val beforeAfterAddPhotoBtn = "+ ছবি যোগ করুন"
    override val beforeAfterAddAfterHint = "+ পরবর্তী ছবি যোগ করুন"
    override val beforeAfterRemovePhotoBtn = "মুছুন"
    override val beforeAfterChooseSourceTitle = "পরবর্তী ছবি যোগ করুন"
    override val beforeAfterComparingLabel = "আগের ও পরবর্তী ছবির তুলনা হচ্ছে..."
    override val beforeAfterDifferencesTitle = "লক্ষণীয় পরিবর্তন"
    override val beforeAfterExpectedUnavailableSpark = "AI ছবি তৈরি (Expected After) বর্তমান ফ্রি Spark প্ল্যানে চালু নয়। আসল পরবর্তী ছবি যোগ করে সরাসরি উন্নতি ও সুস্থতার হার দেখুন।"
    override val beforeAfterOfflineCompareHint = "পরবর্তী ছবি যোগ হয়েছে। সুস্থতার হার ও পরিবর্তন দেখতে ইন্টারনেটে সংযুক্ত হন।"
    override val beforeAfterNoOriginalHint = "পরবর্তী ছবি যোগ হয়েছে, তবে আগের মূল ছবি না থাকায় তুলনা করা যায়নি।"
    override val beforeAfterLoadError = "ছবিটি পড়া যায়নি। অনুগ্রহ করে আবার নির্বাচন করুন।"
    override val takeFollowUpScanBtn = "ফলো-আপ পরীক্ষা"
    override val noFollowUpYetDesc = "চিকিৎসার পর নতুন ছবি তুললে এখানে পাশাপাশি উন্নতি দেখা যাবে।"
    override val followUpBannerTitle = "ফলো-আপ পরীক্ষা চালু"
    override val followUpBannerDescFmt = "পূর্বের পরীক্ষা: %s — নতুন ছবি তুললে পাশাপাশি তুলনা ও সুস্থতার হার আপডেট হবে।"
    override val followUpBannerClear = "বাতিল"
    override val tapToViewFollowUpHint = "বিস্তারিত দেখুন"
    override val reminderDialogTitle = "যত্নের রিমাইন্ডার সেট করুন"
    override val reminderQuickPresetsLabel = "দ্রুত সময় বেছে নিন"
    override val reminderPresetTomorrowMorning = "আগামীকাল সকাল ৮টা"
    override val reminderPresetIn3Days = "৩ দিন পর"
    override val reminderPresetIn1Week = "১ সপ্তাহ পর"
    override val reminderDateLabel = "তারিখ"
    override val reminderTimeLabel = "সময়"
    override val reminderRepeatLabel = "পুনরাবৃত্তি"
    override val reminderRepeatOnce = "একবার"
    override val reminderRepeatDaily = "প্রতিদিন"
    override val reminderRepeatEvery3Days = "৩ দিন পর পর"
    override val reminderRepeatWeekly = "সাপ্তাহিক"
    override val reminderRepeatCustom = "নিজস্ব দিন"
    override val reminderRepeatCustomFmt = "প্রতি %d দিনে"
    override val reminderCustomDaysLabel = "কত দিন পর পর? (১–৯০)"
    override val reminderNoteLabel = "নোট (ঐচ্ছিক)"
    override val reminderNoteHint = "যেমন: ছত্রাকনাশক স্প্রে বা পটাশ প্রয়োগ..."
    override val reminderSaveButton = "রিমাইন্ডার সেভ করুন"
    override val reminderFutureError = "অনুগ্রহ করে ভবিষ্যতের একটি সময় বেছে নিন।"
    override val reminderCustomDaysError = "১ থেকে ৯০ দিনের মধ্যে সংখ্যা দিন।"
    override val reminderScheduledMsg = "যত্নের রিমাইন্ডার নির্ধারিত হয়েছে।"
    override val reminderDoneMsg = "রিমাইন্ডার সম্পন্ন হয়েছে।"
    override val reminderSnoozedMsg = "১ ঘণ্টার জন্য স্নুজ করা হয়েছে।"
    override val reminderDeletedMsg = "রিমাইন্ডার মুছে ফেলা হয়েছে।"
    override val homeRemindersTitle = "আসন্ন যত্নের রিমাইন্ডার"
    override val homeRemindersAddBtn = "+ রিমাইন্ডার"
    override val homeRemindersEmptyTitle = "কোনো আসন্ন রিমাইন্ডার নেই"
    override val homeRemindersEmptyDesc = "যেকোনো পরীক্ষা বা সাধারণ জমির স্প্রে ও পরিচর্যার সময় নির্ধারণ করুন।"
    override val reminderPickerDialogTitle = "কোন পরীক্ষার জন্য রিমাইন্ডার?"
    override val reminderPickerGeneralCare = "সাধারণ ফসল পরিচর্যা (নতুন)"
    override val reminderPickerGeneralCrop = "সাধারণ খামার যত্ন"
    override val nearbyCachedOfflineTitle = "সর্বশেষ সংরক্ষিত কৃষি দোকান ও অফিস (অফলাইন)"
    override val nearbyCachedAtFmt = "সংরক্ষিত: %s"
    override val nearbyCachedEmptyDesc = "অনলাইনে একটি পরীক্ষা করলে নিকটস্থ কীটনাশক, বীজের দোকান ও কৃষি অফিসের তালিকা অফলাইনের জন্য সেভ থাকবে।"
    override val reminderSnoozedBadge = "স্নুজ করা"
    override val reminderDueNowBadge = "এখন সময় হয়েছে"
    override val reminderActionDone = "সম্পন্ন"
    override val reminderActionSnooze = "১ ঘণ্টা পর"
    override val reminderExactAlarmPrompt = "ঠিক সময়ে রিমাইন্ডার পেতে ফোনের অ্যালার্ম অনুমতি দিন।"
    override val reminderExactAlarmEnableBtn = "অনুমতি দিন"
    override val reminderNotifChannelName = "ফসল যত্ন ও চিকিৎসা রিমাইন্ডার"
    override val reminderNotifChannelDesc = "নির্ধারিত সময়ে ফসলের স্প্রে, সার ও ফলো-আপ পরীক্ষার অ্যালার্ট পাঠায়।"
    override val reminderNotifTitleFmt = "যত্নের সময় • %s"
    override val reminderNotifDefaultBodyFmt = "%s — চিকিৎসা বা ফলো-আপ পরীক্ষার সময় হয়েছে।"
    override val loading = "লোড হচ্ছে..."
    override val errorGeneric = "কিছু সমস্যা হয়েছে। আবার চেষ্টা করুন।"
    override val cameraUnavailable = "ক্যামেরা চালু করা যায়নি। গ্যালারি থেকে ছবি বাছুন।"
}

private object EnglishUiStrings : UiStrings {
    override val appTitle = "HealthyCropping"
    override val appSubtitle = "Simple Crop & Plant Advisor"
    override val languagePillBn = "বাংলা"
    override val languagePillEn = "EN"
    override val authHeadline = "Identify plants & check crop health in seconds"
    override val authSubhead = "Snap any leaf, crop, fruit, or flower — get AI identification, origin info, disease triage, and care steps."
    override val authFeature1 = "Zero-selection AI Lens identifies any crop, fruit, or flower (online)"
    override val authFeature2 = "Crop-isolated offline BARI/BRRI color triage & 28+ field guides"
    override val authFeature3 = "Bangla & English voice input + automatic offline scan sync"
    override val signInWithGoogle = "Continue with Google"
    override val signingIn = "Signing in..."
    override val signOut = "Sign out"
    override val signOutConfirmTitle = "Sign out?"
    override val signOutConfirmBody = "You will need to sign in with Google again to view your saved farms and scans."
    override val cancel = "Cancel"
    override val confirm = "Sign out"
    override val navHome = "Home"
    override val navScan = "Scan"
    override val navHistory = "History"
    override val navFarmsAndGuide = "Farms & Guide"
    override val networkOnlineBadge = "Online"
    override val networkOfflineBadge = "Offline"
    override val statusBarOfflineMsg = "You are offline – Basic AI diagnosis is active. Full analysis will sync when internet returns."
    override val pendingSyncBannerTitle = "%d scan(s) queued for AI sync"
    override val pendingSyncBannerSub = "Will automatically analyze and save to History once internet returns."
    override val pendingSyncInProgress = "Auto-syncing queued crop scans..."
    override val pendingSyncNowButton = "Sync Now"
    override val pendingSyncSuccessMsg = "Synced %d queued crop scan(s) to History."
    override val homeGreeting = "Welcome,"
    override val homeFarmerFallback = "Farmer"
    override val homeHeroTitle = "Scan any crop, fruit, or flower right now"
    override val homeHeroSubtitle = "Use AI Lens online without selecting anything, or run crop-specific BARI/BRRI guides offline."
    override val homeScanCta = "Scan Crop or Plant"
    override val homeQuickCropsTitle = "Quick Crop Select"
    override val homeStatsScans = "Total Scans"
    override val homeStatsFarms = "My Farms"
    override val homeStatsHealthy = "Healthy"
    override val homeRecentTitle = "Recent Scans"
    override val homeSeeAll = "See all"
    override val homeNoRecentTitle = "No scans recorded yet"
    override val homeNoRecentDesc = "Tap \"Scan Crop or Plant\" above to diagnose or identify any plant."
    override val cropAuto = "Auto (AI Lens)"
    override val cropRice = "Rice"
    override val cropWheat = "Wheat"
    override val cropPotato = "Potato"
    override val cropChili = "Chili"
    override val cropVegetables = "Vegetables"
    override val cropJute = "Jute & Mustard"
    override val cropMango = "Mango & Litchi"
    override val cropBanana = "Banana & Papaya"
    override val cropFlower = "Flowers & Garden"
    override val cropOther = "Other Crops"
    override val cropTipAuto = "AI Lens: Just snap any crop, fruit, vegetable, or unknown flower — AI identifies the plant, origin & diseases (online)."
    override val cropTipRice = "Tip: Capture the affected rice leaf or panicle clearly in daylight."
    override val cropTipWheat = "Tip: Frame the wheat spike or spotted leaf up close."
    override val cropTipPotato = "Tip: Show both upper and lower leaf surfaces of the potato plant."
    override val cropTipChili = "Tip: Capture curled chili leaves or sunken spots on chili pods clearly."
    override val cropTipVegetables = "Tip: Focus on spots, mildew, or wilting on tomato, brinjal, gourd, or cucumber."
    override val cropTipJute = "Tip: Frame dark stem rot streaks on jute or spots on mustard leaves clearly."
    override val cropTipMango = "Tip: Show young mango leaves, panicles, or dark blossom spots in daylight."
    override val cropTipBanana = "Tip: Capture banana or papaya leaf streaks and spots in natural light."
    override val cropTipFlower = "Tip: Frame the flower petals, buds, and leaves clearly in daylight."
    override val cropTipOther = "Tip: Center the affected maize, pulse, or local crop leaf/stem clearly."
    override val scanHeaderTitle = "Smart Plant & Crop Scan"
    override val scanModeAutoLens = "Auto (AI Lens)"
    override val scanModeSelectCrop = "Select Crop"
    override val scanAutoLensCardTitle = "Google Lens-Style Auto Identification (Online)"
    override val scanAutoLensCardDesc = "No need to pick a crop or flower first — just add a photo. AI detects the species, botanical origin & info, variety, and any disease."
    override val scanAutoLensOfflineTitle = "AI Lens Auto-Identify works online"
    override val scanAutoLensOfflineDesc = "Queue this photo for full AI identification once internet returns, or switch to \"Select Crop\" for instant offline crop-specific guides."
    override val scanAutoLensSwitchManualBtn = "Select Crop for Offline Guide"
    override val scanAutoAnalyzeButton = "Auto-Identify & Diagnose"
    override val scanStep1Crop = "1. Choose Crop"
    override val scanVarietyLabel = "Variety / Sub-type (Optional — or Auto-detect)"
    override val scanVarietyAutoDetect = "Auto-detect (AI)"
    override val scanExtraInfoToggle = "Add extra info (type or speak Bangla/English)"
    override val scanCustomVarietyLabel = "Specific variety (e.g., BRRI Dhan-28, Swarna)"
    override val scanCustomVarietyHint = "Leave blank to let AI auto-detect from the photo"
    override val scanFarmerNotesLabel = "Extra notes (Optional)"
    override val scanFarmerNotesHint = "Tap mic to speak Bangla/English or type here..."
    override val scanStep2Farm = "2. Select Farm (Optional)"
    override val scanNoFarmSelected = "No farm selected"
    override val scanStep3Photo = "3. Add Clear Photo"
    override val scanTakePhoto = "Take Photo"
    override val scanPickGallery = "From Gallery"
    override val scanChangePhoto = "Change Photo"
    override val scanAnalyzeButton = "Diagnose & Identify"
    override val scanAnalyzeOfflineButton = "Run Offline Check & Queue"
    override val scanOfflineNotice = "You are offline. We will analyze leaf color strictly within your selected crop's BARI/BRRI guides and queue for AI sync once online."
    override val scanAnalyzingTitle = "Analyzing photo..."
    override val scanAnalyzingSubtitle = "Identifying species, origin, symptoms, and care steps."
    override val scanPhotoPlaceholder = "Take a clear daylight photo of any leaf, fruit, grain head, or flower"
    override val scanRetry = "Try Again"
    override val scanSavedBadge = "Saved to History"
    override val scanNewScan = "Scan Another Photo"
    override val voiceInputContentDesc = "Voice input (Bangla / English)"
    override val voiceDialogPrompt = "Speak in Bangla or English..."
    override val voiceOfflineFallbackTip = "No offline speech pack found — tap your keyboard mic (Gboard) or type here."
    override val offlineTriageTitle = "Offline Preliminary Check"
    override val offlineTriageSubtitle = "On-device leaf color ratios matched strictly within your chosen crop's BARI/BRRI guides"
    override val offlineQueuedBadge = "Photo queued for automatic AI sync once online"
    override val offlineHealthyLikelyBadge = "Leaf pixel ratios look predominantly healthy green"
    override val offlineAutoSwitchHint = "Full unknown flower/plant auto-identification will run automatically once online. Switch to \"Select Crop\" above for immediate offline crop guides."
    override val offlineMetricsTitle = "Measured Leaf Color Ratios"
    override val offlineMetricGreen = "Healthy Green"
    override val offlineMetricYellow = "Yellowing"
    override val offlineMetricDark = "Dark / Brown Spots"
    override val offlineMetricWhite = "White / Mold Patch"
    override val offlineLowLightHint = "Note: Photo appears dim. Retaking in brighter daylight improves accuracy."
    override val offlineSymptomFilterLabel = "Which symptom matches best? (Tap to refine offline guide)"
    override val symptomDarkSpots = "Dark Spots"
    override val symptomYellowing = "Yellowing"
    override val symptomWhiteMold = "White Mold"
    override val symptomLeafCurl = "Leaf Curl"
    override val offlineMatchedGuidesTitle = "Crop-Specific Offline Guides & Care"
    override val offlineWillAutoSyncNote = "No manual resend needed — once internet reconnects, this photo is analyzed by AI and saved to History automatically."
    override val offlineConfidenceFmt = "Confidence: %d%%"
    override val offlineMetricCurl = "Leaf Curl Risk"
    override val offlineMetricWilting = "Wilting / Dullness Risk"
    override val offlinePrimaryMatchTitle = "Primary Offline Assessment"
    override val offlineAlternativeMatchesTitle = "Other Possible Matches"
    override val offlineImmediateActionsLabel = "Immediate Actions:"
    override val offlinePossibleCauseLabel = "Possible Cause"
    override val offlineAlsoPossibleFmt = "Also possible: %s"
    override val offlineLowConfidenceBanner = "Diagnosis confidence is low — uncertain, please answer a few questions"
    override val offlineQuestionnaireTitle = "Uncertain – Please Answer a Few Questions"
    override val offlineQuestionnaireSubtitle = "Offline confidence is below 45%. Answering these quick questions narrows down the single best match."
    override val offlineQuestionYellowing = "Are the leaves turning yellow?"
    override val offlineQuestionDarkSpots = "Do you see dark or brown spots on leaves or fruit?"
    override val offlineQuestionLeafCurl = "Are young leaves curling or twisting?"
    override val offlineQuestionWhiteCoating = "Is there a white powdery substance?"
    override val offlineQuestionWilting = "Are the leaves or stems wilting/drooping?"
    override val offlineAnswerYes = "Yes"
    override val offlineAnswerNo = "No"
    override val offlineAnswerUnsure = "Unsure"
    override val offlineSetReminderBtn = "Set Care Reminder"
    override val offlineAutoDetectedCropFmt = "Offline estimate: %s"
    override val offlineDetectedCropApplyBtn = "Select Crop for Guide"
    override val resultPlantOverviewTitle = "Plant / Flower Origin & Info"
    override val resultConfidence = "Confidence"
    override val resultStatusHealthy = "Healthy"
    override val resultStatusMild = "Monitor (Mild)"
    override val resultStatusSevere = "Action Needed"
    override val resultSymptomsTitle = "Observed Symptoms"
    override val resultActionsTitle = "Immediate Actions"
    override val resultPreventionTitle = "Prevention Tips"
    override val resultAgronomistTitle = "When to Consult an Agronomist"
    override val resultAgronomistDefault = "Consult your local agricultural extension officer if symptoms spread rapidly."
    override val resultDisclaimer = "Decision-support tool: verify chemical treatments with a certified agronomist before spraying."
    override val resultAskFollowUpTitle = "Ask a Follow-Up Question"
    override val resultAskPlaceholder = "e.g., How can I treat this organically?"
    override val resultSendQuestion = "Ask"
    override val resultQuickQ1 = "What organic treatment works best?"
    override val resultQuickQ2 = "How do I stop spread to nearby plants?"
    override val historyTitle = "Scan History"
    override val historyFilterAll = "All"
    override val historyFilterReminders = "Reminders"
    override val historyActiveReminderBadgeFmt = "Reminder: %s"
    override val historyEmptyTitle = "No scan records yet"
    override val historyEmptySubtitle = "Your plant identifications and crop diagnoses will appear here (also viewable offline)."
    override val historyStartScanBtn = "Start First Scan"
    override val historyDeleteConfirmTitle = "Delete scan record?"
    override val historyDeleteConfirmBody = "This scan diagnosis will be permanently removed."
    override val delete = "Delete"
    override val close = "Close"
    override val tabMyFarms = "My Farms"
    override val tabDiseaseGuide = "Disease Guide"
    override val farmAddButton = "Add New Farm"
    override val farmEmptyTitle = "No farms added yet"
    override val farmEmptySubtitle = "Add your farms or plots to organize crop scans by location."
    override val farmDialogAddTitle = "Add Farm"
    override val farmDialogEditTitle = "Edit Farm"
    override val farmNameLabel = "Farm or Plot Name"
    override val farmNameHint = "e.g., North Plot Boro Rice Field"
    override val farmLocationLabel = "Location / Upazila"
    override val farmLocationHint = "e.g., Bogura Sadar, Bogura"
    override val farmCropLabel = "Primary Crop"
    override val farmPlotsLabel = "Number of Plots"
    override val farmNotesLabel = "Notes (Optional)"
    override val farmSaveButton = "Save Farm"
    override val farmPlotsUnit = "plots"
    override val farmNameRequiredError = "Please enter a farm name."
    override val guideSubtitle = "28+ common Bangladeshi crop & garden diseases (100% offline)"
    override val guideSearchPlaceholder = "Speak or type disease/crop (e.g., chili, wheat rust)..."
    override val guideFilterAllCrops = "All Crops"
    override val guideNoMatches = "No disease entries match your filter."
    override val guideSymptomsLabel = "Symptoms:"
    override val guideControlLabel = "Control & Prevention:"
    override val scanPhotoSavedServerBadge = "Photo saved on server"
    override val notificationChannelName = "Offline Scan Sync Alerts"
    override val notificationChannelDesc = "Notifies you when queued offline crop photos finish cloud AI analysis."
    override val notificationSingleTitle = "AI Analysis Ready • %s"
    override val notificationMultiTitle = "%d Queued Crop Results Ready"
    override val notificationTapToView = "Tap to view diagnosis, nearby agro shops & agriculture office options."
    override val enableSyncAlertsButton = "Enable Sync Alerts"
    override val syncAlertsActiveBadge = "Push alerts enabled for offline-to-online sync results"
    override val locationStepTitle = "Nearby Area Analysis & Agro Shops (GPS)"
    override val locationActiveLabel = "Location active — finds nearby agro dealers & DAE offices"
    override val locationPermissionPrompt = "Allow location to see nearby area analysis, pesticide shops, and your Upazila Agriculture Office."
    override val locationPermissionEnableBtn = "Enable Location"
    override val locationPermissionFallbackHint = "If disabled, your selected farm's location will be used as fallback."
    override val nearbyCardTitle = "Nearby Solutions & Agro Supplies"
    override val nearbyLocationAreaLabel = "Detected Area"
    override val nearbyAdvisoryLabel = "Where to Get Solutions & Treatments"
    override val nearbyAgroSupplyTitle = "Nearby Agro / Pesticide Shops, Markets & Ag Offices"
    override val nearbyAgroNoneMapped = "No agro or pesticide shop mapped within 12 km on OpenStreetMap — use Google Maps below or visit your Upazila Agriculture Office."
    override val nearbyFindAgroMapsBtn = "Find Agro & Pesticide Shops on Maps"
    override val nearbyFindDaeMapsBtn = "Find Upazila Agriculture Office"
    override val openInMapsLabel = "Open in Maps"
    override val actionSetCareReminder = "Set Care Reminder"
    override val actionMarkTreated = "Mark Treated"
    override val treatmentStartedBadgeFmt = "Treatment started: %s"
    override val treatmentStartedSuccessMsg = "Treatment start recorded."
    override val beforeAfterTitle = "Before & After Comparison"
    override val beforeAfterModeActual = "Actual After"
    override val beforeAfterModeExpected = "Expected After (AI)"
    override val recoveryProbabilityLabel = "Recovery Probability"
    override val beforeLabel = "Before (Original)"
    override val afterFollowUpLabel = "After"
    override val beforeAfterAddPhotoBtn = "+ Add Photo"
    override val beforeAfterAddAfterHint = "+ Add After Photo"
    override val beforeAfterRemovePhotoBtn = "Remove"
    override val beforeAfterChooseSourceTitle = "Add After Photo"
    override val beforeAfterComparingLabel = "Comparing before & after photos..."
    override val beforeAfterDifferencesTitle = "Observed Differences"
    override val beforeAfterExpectedUnavailableSpark = "AI image generation (Expected After) is unavailable on the Spark plan. Switch to \"Actual After\" to upload a real follow-up photo and compare recovery."
    override val beforeAfterOfflineCompareHint = "After photo added. Connect to the internet to calculate recovery probability and differences."
    override val beforeAfterNoOriginalHint = "After photo added. Original photo is missing so visual comparison cannot run."
    override val beforeAfterLoadError = "Could not load the selected photo. Please try again."
    override val takeFollowUpScanBtn = "Full Follow-Up Scan"
    override val noFollowUpYetDesc = "Take or choose a follow-up photo to compare recovery."
    override val followUpBannerTitle = "Follow-Up Re-Scan Active"
    override val followUpBannerDescFmt = "Comparing against: %s — capture a new photo to update recovery comparison."
    override val followUpBannerClear = "Cancel"
    override val tapToViewFollowUpHint = "View details"
    override val reminderDialogTitle = "Set Care Reminder"
    override val reminderQuickPresetsLabel = "Quick Presets"
    override val reminderPresetTomorrowMorning = "Tomorrow 8 AM"
    override val reminderPresetIn3Days = "In 3 Days"
    override val reminderPresetIn1Week = "In 1 Week"
    override val reminderDateLabel = "Date"
    override val reminderTimeLabel = "Time"
    override val reminderRepeatLabel = "Repeat"
    override val reminderRepeatOnce = "Once"
    override val reminderRepeatDaily = "Daily"
    override val reminderRepeatEvery3Days = "Every 3 Days"
    override val reminderRepeatWeekly = "Weekly"
    override val reminderRepeatCustom = "Custom"
    override val reminderRepeatCustomFmt = "Every %d days"
    override val reminderCustomDaysLabel = "Repeat every X days (1–90)"
    override val reminderNoteLabel = "Care note (Optional)"
    override val reminderNoteHint = "e.g., Spray fungicide or inspect new leaves..."
    override val reminderSaveButton = "Save Reminder"
    override val reminderFutureError = "Please select a future date and time."
    override val reminderCustomDaysError = "Enter a valid interval between 1 and 90 days."
    override val reminderScheduledMsg = "Care reminder scheduled."
    override val reminderDoneMsg = "Reminder marked done."
    override val reminderSnoozedMsg = "Snoozed for 1 hour."
    override val reminderDeletedMsg = "Reminder removed."
    override val homeRemindersTitle = "Upcoming Care Reminders"
    override val homeRemindersAddBtn = "+ Add Reminder"
    override val homeRemindersEmptyTitle = "No upcoming care reminders"
    override val homeRemindersEmptyDesc = "Schedule spray, fertilizer, or follow-up check alerts for any scan or general plot care."
    override val reminderPickerDialogTitle = "Choose Scan for Reminder"
    override val reminderPickerGeneralCare = "General Plot Care (New)"
    override val reminderPickerGeneralCrop = "General Farm Care"
    override val nearbyCachedOfflineTitle = "Last Cached Agro Shops & Offices (Offline)"
    override val nearbyCachedAtFmt = "Cached: %s"
    override val nearbyCachedEmptyDesc = "Run a scan while online to save nearby pesticide, seed shops, and agriculture offices for offline access."
    override val reminderSnoozedBadge = "Snoozed"
    override val reminderDueNowBadge = "Due now"
    override val reminderActionDone = "Done"
    override val reminderActionSnooze = "Snooze 1h"
    override val reminderExactAlarmPrompt = "Allow exact alarms for on-time treatment alerts."
    override val reminderExactAlarmEnableBtn = "Allow"
    override val reminderNotifChannelName = "Crop Care & Treatment Reminders"
    override val reminderNotifChannelDesc = "Alerts you at scheduled crop spray, fertilizer, and follow-up scan times."
    override val reminderNotifTitleFmt = "Care Time • %s"
    override val reminderNotifDefaultBodyFmt = "%s — Time for scheduled care or follow-up check."
    override val loading = "Loading..."
    override val errorGeneric = "Something went wrong. Please try again."
    override val cameraUnavailable = "Camera unavailable. Please pick an image from Gallery."
}
