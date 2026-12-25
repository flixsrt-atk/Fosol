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
    val authSessionExpiredTitle: String
    val authSessionExpiredDesc: String
    val authReauthenticateBtn: String
    val authReauthSuccessMsg: String
    val cancel: String
    val confirm: String
    // Bottom Navigation
    val navHome: String
    val navScan: String
    val navHistory: String
    val navFarmsAndGuide: String
    val navFarmsTab: String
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
    val scanPhotoPromptTitle: String
    val scanOptionalDetailsTitle: String
    val scanOptionalDetailsEmpty: String
    val scanOptionalFarmLabel: String
    val scanCropLabel: String
    // Voice Input
    val voiceInputContentDesc: String
    val voiceDialogPrompt: String
    val voiceOfflineFallbackTip: String
    // Offline Preliminary Analysis
    val offlineTriageTitle: String
    val offlineRoughCheckBadge: String
    val offlineExpandSignalsLabel: String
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
    val resultLowTrustHeaderTitle: String
    val resultSafetyLine: String
    val resultMoreDetailsToggle: String
    val resultSevereConsultOfficer: String
    val resultAskFollowUpTitle: String
    val resultAskPlaceholder: String
    val resultSendQuestion: String
    val resultQuickQ1: String
    val resultQuickQ2: String
    // History Screen
    val historyTitle: String
    val historySearchHint: String
    val historyCountFmt: String
    val historyFilterAll: String
    val historyFilterReminders: String
    val historyActiveReminderBadgeFmt: String
    val historyEmptyTitle: String
    val historyEmptySubtitle: String
    val historyFilterEmptyTitle: String
    val historyFilterEmptySubtitle: String
    val historyClearFiltersBtn: String
    val historySelectPromptTitle: String
    val historySelectPromptSubtitle: String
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
    val farmCountFmt: String
    val farmScanCountFmt: String
    val farmNoScansYet: String
    val farmDeleteConfirmTitle: String
    val farmDeleteConfirmBodyFmt: String
    val farmsSupportingPaneTitle: String
    val guideSubtitle: String
    val guideSearchPlaceholder: String
    val guideFilterAllCrops: String
    val guideNoMatches: String
    val guideCountFmt: String
    val guideClearFiltersBtn: String
    val guideMoreDetailsLabel: String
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
    val nearbyDefaultAdvisoryFallback: String
    val nearbyBangladeshAreaFallback: String
    val openInMapsLabel: String
    val guidePossibleCauseTitle: String
    val guidePreventionTitle: String
    val guideScanThisCropBtn: String
    val translatingResultLabel: String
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
    val beforeAfterPickScanHint: String
    val beforeAfterEmptyHint: String
    val beforeAfterEmptyCta: String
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
    // Top Bar Overflow Menu
    val topBarMoreOptionsDesc: String
    val menuNearbyShops: String
    val menuReminders: String
    val menuThemeAndColors: String
    // Theme & Wallpaper Color Customizer
    val themeCustomizeContentDesc: String
    val themeDialogTitle: String
    val themeDialogSubtitle: String
    val themeBackDesc: String
    val themeFollowSystemTitle: String
    val themeFollowSystemDesc: String
    val themeBrightnessLabel: String
    val themeBrightnessModeSubtitle: String
    val themeBrightnessSystem: String
    val themeBrightnessAuto: String
    val themeBrightnessAutoHint: String
    val themeBrightnessLight: String
    val themeBrightnessDark: String
    val themeColorPaletteLabel: String
    val themePresetBotanical: String
    val themePresetOcean: String
    val themePresetAmber: String
    val themePresetBerry: String
    val themePresetViolet: String
    val themePresetSlate: String
    val themePresetRed: String
    val themePresetGreen: String
    val themePresetTeal: String
    val themePresetIndigo: String
    val themePresetPink: String
    val themePresetYellow: String
    val themeMoreColorsTitle: String
    val themeMoreColorsDesc: String
    val themeAdditionalColorsLabel: String
    val themeCustomColorLabel: String
    val themeCustomHueLabel: String
    val themeCustomHexLabel: String
    val themeCustomHexApplyBtn: String
    val themeCustomHexError: String
    val themePreviewTitle: String
    val themePreviewSubtitle: String
    val themeWallpaperApiUnavailable: String
    val themeModeSageTitle: String
    val themeModeSageDesc: String
    val themeModeSystemWallpaperTitle: String
    val themeModeSystemWallpaperDesc: String
    val themeModeSystemWallpaperEmpty: String
    val themePickWallpaperBtn: String
    val themePickPhotoTitle: String
    val themePickPhotoDesc: String
    val themeExtractedSwatchesLabel: String
    val themeDoneBtn: String
    // Reminder Bar, Alarm Setter & Reminder Hub
    val reminderBarNoReminder: String
    val reminderBarNextFmt: String
    val reminderBarSetOrEdit: String
    val reminderSetterHeader: String
    val reminderSetterEditHeader: String
    val reminderDateToday: String
    val reminderDateTomorrow: String
    val reminderDatePick: String
    val reminderPreviousLabel: String
    val reminderHubTitle: String
    val reminderHubIconDesc: String
    val reminderHubFilterUpcoming: String
    val reminderHubFilterCompleted: String
    val reminderHubFilterAll: String
    val reminderHubEmptyCompleted: String
    val reminderHubTapEditHint: String
    val reminderHubViewScanBtn: String
    val reminderHubEditBtn: String
    val reminderCompletedBadge: String
    val reminderUpdatedMsg: String
    // Nearby Places & Google Maps
    val nearbyScreenTitle: String
    val nearbyTopBarContentDesc: String
    val nearbyHomeCardTitle: String
    val nearbyHomeCardSubtitle: String
    val nearbyHomeCardCta: String
    val nearbyViewAllMapBtn: String
    val nearbyViewMapTab: String
    val nearbyViewListTab: String
    val nearbyRefreshContentDesc: String
    val nearbyFilterAll: String
    val nearbyFilterPesticide: String
    val nearbyFilterSeed: String
    val nearbyFilterKrishiOffice: String
    val nearbyFilterMarket: String
    val nearbyDistanceRadiusLabel: String
    val nearbyDistanceKmFmt: String
    val nearbyOpenGoogleMapsBtn: String
    val nearbyNavigateBtn: String
    val nearbyCallBtn: String
    val nearbyAddressLabel: String
    val nearbyPhoneLabel: String
    val nearbyApproxLocationBanner: String
    val nearbyGpsOffBanner: String
    val nearbyTurnOnGpsBtn: String
    val nearbyApproxPermissionBanner: String
    val nearbyAllowPreciseBtn: String
    val nearbyWeakGpsSignalBanner: String
    val nearbyRefreshGpsBtn: String
    val nearbyPermissionRequiredTitle: String
    val nearbyPermissionRequiredDesc: String
    val nearbyAllowLocationBtn: String
    val nearbyEmptyFilterTitle: String
    val nearbyEmptyFilterDesc: String
    val nearbyOfflineCacheNotice: String
    val nearbyYouAreHere: String
    val nearbyPlacesCountFmt: String
    val nearbyZoomInDesc: String
    val nearbyZoomOutDesc: String
    val nearbyRecenterDesc: String
    val nearbyViewOnMapsBtn: String
    val nearbyLiveMapBadge: String
    val nearbyOsmAttributionLabel: String
    val nearbyOsmAttributionContentDesc: String
    val nearbyOsmReportIssueLabel: String
    val nearbyResetFiltersBtn: String
    val nearbyExpandedListTitle: String
    val nearbyTilesUnavailableNotice: String
    val nearbyFallbackDirectoryBanner: String
    val nearbyFallbackBadge: String
    // Grounded Diagnosis: Trust Tiers, Retake Advice, Differentials & Product Guide
    val trustLevelHighLabel: String
    val trustLevelMediumLabel: String
    val trustLevelLowLabel: String
    val trustLevelRetakeLabel: String
    val trustLevelPreliminaryLabel: String
    val retakeCardTitle: String
    val retakeCardActionBtn: String
    val imageIssueBlurryTip: String
    val imageIssueTooDarkTip: String
    val imageIssueTooFarTip: String
    val imageIssueNotPlantTip: String
    val imageIssueGlareTip: String
    val candidateDiseasesTitle: String
    val candidateDiseasesLowTrustTitle: String
    val candidateDiseasesSubtitle: String
    val recommendedProductsTitle: String
    val recommendedProductsActiveIngredientLabel: String
    val recommendedProductsDoseLabel: String
    val recommendedProductsWaitingPeriodLabel: String
    val recommendedProductsGearLabel: String
    val recommendedProductsMaxAppsFmt: String
    val recommendedProductsReapplyFmt: String
    val recommendedProductsSourceLabel: String
    val recommendedProductsVerifyBadge: String
    val recommendedProductsDisclaimer: String
    // Phase 2: Text Size, Home Today Card, Farm Strip & Grouped Reminders
    val themeTextSizeLabel: String
    val themeTextSizeNormal: String
    val themeTextSizeLarge: String
    val themeTextSizeExtraLarge: String
    val homeTodayTitle: String
    val homeTodayDueFmt: String
    val homeTodayActiveTreatmentFmt: String
    val homeTodayClearDesc: String
    val homeTodayFirstScanAction: String
    val homeTodayReviewRemindersAction: String
    val homeTodayAddFarmAction: String
    val homeWeatherRiskCheckLabel: String
    val homeWeatherRiskTodoStatus: String
    val homeWeatherRiskDisabledStatus: String
    val homeAddFirstFarmTitle: String
    val homeAddFirstFarmDesc: String
    val homeAddFirstFarmBtn: String
    val homeFarmHealthTitle: String
    val homeFarmCountFmt: String
    val homeHealthyCountFmt: String
    val homeAttentionCountFmt: String
    val homeManageFarmsBtn: String
    val homeRemindersGroupToday: String
    val homeRemindersGroupTomorrow: String
    val homeRemindersGroupLater: String
    val homeRemindersCompactEmpty: String
    // Phase 3: Share Diagnosis Report, Helpfulness Feedback & Weather Risk Readiness
    val actionShareDiagnosis: String
    val shareDiagnosisChooserTitle: String
    val shareReportHeader: String
    val shareReportCropLabel: String
    val shareReportDiseaseLabel: String
    val shareReportStatusLabel: String
    val shareReportConfidenceLabel: String
    val shareReportSummaryLabel: String
    val shareReportActionsLabel: String
    val shareReportProductsLabel: String
    val shareReportSafetyFooter: String
    val shareOfflinePreliminaryNote: String
    val feedbackCardTitle: String
    val feedbackYesBtn: String
    val feedbackNoBtn: String
    val feedbackReasonPrompt: String
    val feedbackReasonWrongCrop: String
    val feedbackReasonWrongDisease: String
    val feedbackReasonUnclearSteps: String
    val feedbackThanksTitle: String
    val feedbackThanksPositiveDesc: String
    val feedbackThanksNegativeDesc: String
    val weatherRiskDialogDesc: String
    val weatherRiskStatusOn: String
    val weatherRiskStatusOff: String
    // Generic
    val loading: String
    val errorGeneric: String
    val cameraUnavailable: String
    val scanBlurWarningTitle: String
    val scanBlurWarningDesc: String
    val scanCheckingPlantLabel: String
    val scanPlantDetectedBadge: String
    val scanNotPlantTitle: String
    val scanNotPlantTitleDetectedFmt: String
    val scanNotPlantDescGeneric: String
    val scanNotPlantDescDetectedFmt: String
    val scanNotPlantDismissBtn: String
    val scanNotPlantTryAgainBtn: String
    val scanDailyCapWarningTitleFmt: String
    val scanDailyCapWarningDesc: String
    // Phase 2 completion UI strings
    val actionReadAloud: String
    val actionStopReading: String
    val resultWhatToDoNowTitle: String
    val resultCauseTitle: String
    val resultAskAgronomistBtn: String
    val scanStageCheckingQuality: String
    val scanStageCheckingSpots: String
    val scanStageBuildingPlan: String
    val scanAnalyzingLeaveHint: String
    val historyGroupThisWeek: String
    val historyGroupEarlier: String
    val retryButton: String
    val farmOpenPlansFmt: String
    val farmRiskLow: String
    val farmRiskMedium: String
    val farmRiskHigh: String
    val recoveryTimelineTitle: String
    val nearbyBottomSheetPlacesTitle: String
    val onboardingSkipBtn: String
    val onboardingNextBtn: String
    val onboardingFinishBtn: String
    val onboardingLangTitle: String
    val onboardingLangDesc: String
    val onboardingPrefsTitle: String
    val onboardingPrefsDesc: String
    val onboardingDistrictLabel: String
    val onboardingDistrictHint: String
    val onboardingCropsLabel: String
    val onboardingFarmTitle: String
    val onboardingFarmDesc: String
    val permCameraTitle: String
    val permCameraDesc: String
    val permLocationTitle: String
    val permLocationDesc: String
    val permNotifTitle: String
    val permNotifDesc: String
    val permAllowBtn: String
    val permNotNowBtn: String
    val notificationBackgroundScanTitleFmt: String
    val notificationBackgroundScanBody: String
    // Live Crop Weather & Spray Advisory
    val weatherLoadingLabel: String
    val weatherUnavailableShort: String
    val weatherRiskLevelLow: String
    val weatherRiskLevelModerate: String
    val weatherRiskLevelHigh: String
    val weatherSpraySuitableLabel: String
    val weatherSprayAvoidLabel: String
    val weatherHumidityShortFmt: String
    val weatherWindLabel: String
    val weatherRainChanceLabel: String
    val weatherRainAmountLabel: String
    val weatherRainMmFmt: String
    val weatherWindMsFmt: String
    val weatherFeelsLikeFmt: String
    val weatherForecast3DayTitle: String
    val weatherRefreshBtn: String
    val weatherOfflineCacheHint: String
    val weatherFetchFailedHint: String
    val weatherCondClear: String
    val weatherCondPartlyCloudy: String
    val weatherCondCloudy: String
    val weatherCondFog: String
    val weatherCondDrizzle: String
    val weatherCondRain: String
    val weatherCondHeavyRain: String
    val weatherCondSnow: String
    val weatherCondStorm: String
    val weatherAdviceHighRisk: String
    val weatherAdviceModerateRisk: String
    val weatherAdviceLowRisk: String
    val weatherChipLiveFmt: String
    val weatherTodayLabel: String
    val weatherTomorrowLabel: String
    // Phase 3: Pagination & Account Data Deletion
    val loadMoreScansBtn: String
    val menuAccountAndData: String
    val accountDeleteDialogTitle: String
    val accountDeleteDialogSummary: String
    val accountDeleteDataList: String
    val accountDeleteKeepLanguageNote: String
    val accountDeleteCheckboxLabel: String
    val accountDeleteConfirmBtn: String
    val accountDeleteOfflineError: String
    val accountDeleteStepReauth: String
    val accountDeleteStepCloud: String
    val accountDeleteStepLocal: String
    val accountDeleteStepAuth: String
    val accountDeleteFailedHint: String
    // Phase 4: Features 4.1 - 4.10
    val growthStageSeedling: String
    val growthStageVegetative: String
    val growthStageFlowering: String
    val growthStageFruiting: String
    val growthStageMature: String
    val growthStageUnknown: String
    val planStatusActive: String
    val planStatusImproving: String
    val planStatusSame: String
    val planStatusWorse: String
    val planStatusCompleted: String
    val treatmentPlanCardTitle: String
    val treatmentPlanFollowUpDaysLabel: String
    val treatmentPlanDayFmt: String
    val treatmentPlanEditDaysBtn: String
    val treatmentPlanDayOffsetFmt: String
    val treatmentPlanTakeFollowUpBtn: String
    val treatmentPlanWorseEscalateNotice: String
    val guidedCaptureTitle: String
    val guidedCaptureReady: String
    val guidedCaptureMoveCloser: String
    val guidedCaptureMoreLight: String
    val guidedCaptureHoldSteady: String
    val guidedCaptureGhostHint: String
    val guidedCaptureUseAnyway: String
    val guidedCaptureShutterBtn: String
    val guidedCaptureFallbackSystemBtn: String
    val ttsPauseBtn: String
    val ttsResumeBtn: String
    val ttsSpeedLabel: String
    val ttsBanglaMissingTitle: String
    val ttsBanglaMissingBody: String
    val ttsOpenSettingsBtn: String
    val weatherAlertChannelName: String
    val weatherAlertChannelDesc: String
    val weatherAlertTitleFmt: String
    val weatherAlertBodyHint: String
    val weatherRiskHigh: String
    val weatherRiskModerate: String
    val weatherRiskLow: String
    val weatherAttributionText: String
    val weatherAlertsMuteLabel: String
    val weatherAlertsMutedBadge: String
    val weatherLastUpdatedFmt: String
    val escalateSectionTitle: String
    val escalateCallKrishiCenterBtn: String
    val escalateCallUpazilaOfficeFmt: String
    val escalateServiceHoursNote: String
    val feedbackSelectCropLabel: String
    val feedbackSelectDiseaseLabel: String
    val feedbackNotSureOption: String
    val feedbackPhotoConsentCheckbox: String
    val feedbackSubmitBtn: String
    val menuLocalUnits: String
    val localUnitsDialogTitle: String
    val localUnitsAreaUnitLabel: String
    val localUnitsBighaSizeLabel: String
    val localUnitsDoseModeLabel: String
    val localUnitsDosePerLiter: String
    val localUnitsDosePerTank: String
    val localUnitsTankSizeLabel: String
    val localUnitsVerifiedOnlyHint: String
    val timelineTrendBaseline: String
    val timelineTrendImproving: String
    val timelineTrendSame: String
    val timelineTrendWorse: String
    val timelineDeltaFmt: String
    val farmGrowthStageLabel: String
    val farmAreaLabel: String
    val farmAreaValueHint: String
    val farmPlantingDateLabel: String
    val farmHarvestDateLabel: String
    val farmClearDateBtn: String
    val farmPreHarvestConflictFmt: String
    val resultReadMoreGuideBtn: String
    val guideSimilarDiseasesTitle: String
    // Phase 5: Algorithms & On-Device ML
    val duplicateScanTitle: String
    val duplicateScanDesc: String
    val duplicateScanViewResultBtn: String
    val duplicateScanAnywayBtn: String
    val recoveryEstimateLabel: String
    // Phase 6: Safety Nets & Compliance
    val inAppUpdateAvailableTitle: String
    val inAppUpdateReadyTitle: String
    val inAppUpdateActionBtn: String
    val inAppUpdateRestartBtn: String
    val inAppUpdateDismissBtn: String
    val menuPrivacyPolicy: String
    val accountDeleteWebLinkBtn: String
    // Part A: Localized AI error taxonomy, image load errors, post-AI save warnings & debug sheet
    val aiErrorServerBusy: String
    val aiErrorTimeout: String
    val aiErrorQuotaExceeded: String
    val aiErrorContentBlocked: String
    val aiErrorResponseStopped: String
    val aiErrorPermissionOrConfig: String
    val aiErrorUnsupportedRegion: String
    val aiErrorInvalidResponse: String
    val aiErrorSessionReset: String
    val aiErrorOnDeviceUnavailable: String
    val aiErrorNetwork: String
    val aiErrorUnexpectedTransient: String
    val aiErrorOutOfMemory: String
    val scanPhotoLoadError: String
    val scanPhotoMemoryError: String
    val scanSaveFailedTitle: String
    val scanSavePermissionDeniedDesc: String
    val scanSaveGenericDesc: String
    val scanRetrySaveBtn: String
    val scanSaveSuccessToast: String
    val debugLastErrorMenuTitle: String
    val debugLastErrorSheetTitle: String
    val debugLastErrorEmpty: String
    val debugLastErrorClearBtn: String
    // Part B: Verified product fallback, DAE directory link & weather risk early estimate
    val resultAskOfficerProduct: String
    val nearbyDaeWebsiteBtn: String
    val weatherRiskEarlyEstimateLabel: String
    // Part C: Offline Privacy Policy & Terms of Use viewer
    val menuTermsOfUse: String
    val legalOfflineBadge: String
    val legalDraftBadge: String
    val legalOpenWebBtn: String
    val legalEffectiveDateLabel: String
    val legalVersionLabel: String
    val legalEntityLabel: String
    val legalCloseBtn: String
    // Part D: Consent Gate & Terms & Privacy management
    val consentTitle: String
    val consentSubtitle: String
    val consentSummaryHeading: String
    val consentBulletCollect: String
    val consentBulletAiPhotos: String
    val consentBulletNotProfessional: String
    val consentBulletDiagnostics: String
    val consentBulletDeleteAnytime: String
    val consentDocsHint: String
    val consentAgreeCheckboxLabel: String
    val consentAnalyticsToggleLabel: String
    val consentAnalyticsToggleSub: String
    val consentAcceptContinueBtn: String
    val consentTermsLinkLabel: String
    val consentPrivacyLinkLabel: String
    val consentDeclineBtn: String
    val consentDeclineDialogTitle: String
    val consentDeclineDialogBody: String
    val consentReviewAgainBtn: String
    val consentExitAppBtn: String
    val menuTermsAndPrivacy: String
    val drawerOpenMenuDesc: String
    val drawerLanguageTitle: String
    val menuAbout: String
    val syncNowDesc: String
    val drawerDefaultUserName: String
    val termsPrivacyTitle: String
    val termsPrivacyAcceptedVersionFmt: String
    val termsPrivacyAcceptedDateFmt: String
    val termsPrivacyAnalyticsTitle: String
    val termsPrivacyWithdrawTitle: String
    val termsPrivacyWithdrawDesc: String
    val termsPrivacyWithdrawBtn: String
    val fontLicensesBtn: String
    val fontLicensesDialogTitle: String
    val fontLicensesKalpurushTitle: String
    val fontLicensesGoogleSansFlexTitle: String
    val aboutTitle: String
    val aboutBackDesc: String
    val aboutAccountSectionTitle: String
    val aboutFarmsSectionTitle: String
    val aboutTotalFarmsLabel: String
    val aboutCropLabel: String
    val aboutAreaLabel: String
    val aboutStageLabel: String
    val aboutAreaNotSet: String
    val aboutAppInfoSectionTitle: String
    val aboutVersionTitle: String
    val aboutVersionValueFmt: String
    val aboutFontLicensesTitle: String
    val aboutFontLicensesSubtitle: String
    val aboutWeatherCreditTitle: String
    val aboutWeatherLicenseLink: String
    val aboutWeatherLicenseDesc: String
    // Agri Feed & Unified Notifications
    val feedTitle: String
    val feedOpenDesc: String
    val feedSearchHint: String
    val feedSearchDesc: String
    val feedSavedFilterDesc: String
    val feedSavedEmptyTitle: String
    val feedSavedEmptySubtitle: String
    val feedCatForYou: String
    val feedCatBdAgri: String
    val feedCatPesticideTech: String
    val feedCatCropRisks: String
    val feedRiskBannerTitleFmt: String
    val feedRiskBannerDetailFmt: String
    val feedRiskFogBlightReason: String
    val feedRiskRainReasonFmt: String
    val feedRiskHumidityReasonFmt: String
    val feedRiskWindReasonFmt: String
    val feedRiskNotifEnabledChip: String
    val feedRiskEnableNotifBtn: String
    val feedReadFullArticleBtn: String
    val feedShareBtn: String
    val feedBookmarkBtn: String
    val feedBookmarkedBtn: String
    val feedLikeDesc: String
    val feedUnlikeDesc: String
    val feedMoreDesc: String
    val feedOfflineBanner: String
    val feedLoadErrorMessage: String
    val feedEmptyTitle: String
    val feedEmptySubtitle: String
    val feedRetryBtn: String
    val feedJustNow: String
    val feedMinutesAgoFmt: String
    val feedHoursAgoFmt: String
    val feedDaysAgoFmt: String
    val feedNotifUnifiedHint: String
}

fun stringsFor(language: AppLanguage): UiStrings = when (language) {
    AppLanguage.BANGLA -> BanglaUiStrings
    AppLanguage.ENGLISH -> EnglishUiStrings
}

private object BanglaUiStrings : UiStrings {
    override val appTitle = "সুস্থ ফসল"
    override val appSubtitle = "স্মার্ট ফসল পরামর্শ"
    override val languagePillBn = "বাংলা"
    override val languagePillEn = "EN"
    override val authHeadline = "মুহূর্তেই ফসলের রোগ চিনুন"
    override val authSubhead = "পাতা, ফল বা ফুলের ছবি তুলে সহজ সমাধান পান।"
    override val authFeature1 = "এআই লেন্সে যেকোনো উদ্ভিদ শনাক্ত"
    override val authFeature2 = "অফলাইন গাইড ও ২৮+ রোগের পরামর্শ"
    override val authFeature3 = "ভয়েস ইনপুট ও অটো-সিঙ্ক"
    override val signInWithGoogle = "Google দিয়ে শুরু করুন"
    override val signingIn = "প্রবেশ করা হচ্ছে..."
    override val signOut = "লগ আউট"
    override val signOutConfirmTitle = "লগ আউট করবেন?"
    override val signOutConfirmBody = "আবার ব্যবহার করতে Google দিয়ে প্রবেশ করুন।"
    override val authSessionExpiredTitle = "সেশন মেয়াদ শেষ হয়েছে"
    override val authSessionExpiredDesc = "নিরাপত্তার কারণে আবার Google দিয়ে প্রবেশ করুন। আপনার তোলা ছবি ও নোট নিরাপদ থাকবে।"
    override val authReauthenticateBtn = "আবার প্রবেশ করুন"
    override val authReauthSuccessMsg = "সেশন নবায়ন হয়েছে। এখন আবার চেষ্টা করুন।"
    override val cancel = "বাতিল"
    override val confirm = "লগ আউট"
    override val navHome = "হোম"
    override val navScan = "পরীক্ষা"
    override val navHistory = "ইতিহাস"
    override val navFarmsAndGuide = "খামার ও গাইড"
    override val navFarmsTab = "খামার"
    override val networkOnlineBadge = "অনলাইন"
    override val networkOfflineBadge = "অফলাইন"
    override val statusBarOfflineMsg = "অফলাইন - প্রাথমিক পরীক্ষা চালু; অনলাইনে সিঙ্ক হবে।"
    override val pendingSyncBannerTitle = "%dটি ছবি সিঙ্কের অপেক্ষায়"
    override val pendingSyncBannerSub = "অনলাইন হলেই স্বয়ংক্রিয়ভাবে পরীক্ষা হবে।"
    override val pendingSyncInProgress = "ছবি সিঙ্ক হচ্ছে..."
    override val pendingSyncNowButton = "সিঙ্ক করুন"
    override val pendingSyncSuccessMsg = "%dটি ছবির পরীক্ষা সম্পন্ন হয়েছে।"
    override val homeGreeting = "স্বাগতম,"
    override val homeFarmerFallback = "কৃষক বন্ধু"
    override val homeHeroTitle = "ছবি তুলে ফসল পরীক্ষা করুন"
    override val homeHeroSubtitle = "অনলাইনে অটো শনাক্ত, অফলাইনে ফসল গাইড।"
    override val homeScanCta = "ছবি তুলে পরীক্ষা করুন"
    override val homeQuickCropsTitle = "দ্রুত ফসল বাছুন"
    override val homeStatsScans = "পরীক্ষা"
    override val homeStatsFarms = "খামার"
    override val homeStatsHealthy = "সুস্থ"
    override val homeRecentTitle = "সাম্প্রতিক পরীক্ষা"
    override val homeSeeAll = "সব দেখুন"
    override val homeNoRecentTitle = "এখনো কোনো পরীক্ষা নেই"
    override val homeNoRecentDesc = "শুরু করতে উপরের স্ক্যান বোতামে ট্যাপ করুন।"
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
    override val cropOther = "অন্যান্য"
    override val cropTipAuto = "যেকোনো পাতা, ফল বা ফুলের পরিষ্কার ছবি দিন।"
    override val cropTipRice = "দিনের আলোতে ধানের পাতা বা শীষ কাছ থেকে তুলুন।"
    override val cropTipWheat = "গমের শীষ বা পাতার দাগ মাঝখানে রেখে তুলুন।"
    override val cropTipPotato = "আলু পাতার উপরের ও নিচের দাগ স্পষ্ট দেখান।"
    override val cropTipChili = "কোঁকড়ানো পাতা বা মরিচের দাগ পরিষ্কারভাবে তুলুন।"
    override val cropTipVegetables = "আক্রান্ত পাতা বা ফলের দাগ কাছ থেকে তুলুন।"
    override val cropTipJute = "পাটের কাণ্ড বা সরিষা পাতার দাগ স্পষ্ট ধরুন।"
    override val cropTipMango = "আমের পাতা, মুকুল বা ফলের দাগ পরিষ্কার তুলুন।"
    override val cropTipBanana = "কলা বা পেঁপে পাতার দাগ দিনের আলোতে তুলুন।"
    override val cropTipFlower = "ফুলের পাপড়ি, পাতা ও কুঁড়ি পরিষ্কার তুলুন।"
    override val cropTipOther = "আক্রান্ত অংশ মাঝখানে রেখে পরিষ্কার ছবি তুলুন।"
    override val scanHeaderTitle = "ফসল পরীক্ষা"
    override val scanModeAutoLens = "স্বয়ংক্রিয় (AI)"
    override val scanModeSelectCrop = "ফসল বাছুন"
    override val scanAutoLensCardTitle = "অটো শনাক্তকরণ (অনলাইন)"
    override val scanAutoLensCardDesc = "যেকোনো গাছ বা ফুলের ছবি দিন - নাম ও রোগ আপনাআপনি চিনবে।"
    override val scanAutoLensOfflineTitle = "অটো লেন্সের জন্য ইন্টারনেট প্রয়োজন"
    override val scanAutoLensOfflineDesc = "ছবি জমা রাখুন বা \"ফসল বাছুন\" ট্যাব ব্যবহার করুন।"
    override val scanAutoLensSwitchManualBtn = "ফসল বাছুন"
    override val scanAutoAnalyzeButton = "শনাক্ত ও পরীক্ষা করুন"
    override val scanStep1Crop = "১. ফসল"
    override val scanVarietyLabel = "জাত (ঐচ্ছিক)"
    override val scanVarietyAutoDetect = "স্বয়ংক্রিয় (AI)"
    override val scanExtraInfoToggle = "বাড়তি তথ্য দিন (লিখুন বা বলুন)"
    override val scanCustomVarietyLabel = "জাতের নাম (যেমন: ব্রি ধান-২৮)"
    override val scanCustomVarietyHint = "খালি রাখলে AI অনুমান করবে"
    override val scanFarmerNotesLabel = "বাড়তি তথ্য (ঐচ্ছিক)"
    override val scanFarmerNotesHint = "মাইক চাপুন বা লিখুন..."
    override val scanStep2Farm = "২. খামার (ঐচ্ছিক)"
    override val scanNoFarmSelected = "বাছা হয়নি"
    override val scanStep3Photo = "৩. ছবি দিন"
    override val scanTakePhoto = "ক্যামেরা"
    override val scanPickGallery = "গ্যালারি"
    override val scanChangePhoto = "বদলান"
    override val scanAnalyzeButton = "শনাক্ত ও পরামর্শ দেখুন"
    override val scanAnalyzeOfflineButton = "অফলাইন পরীক্ষা করুন"
    override val scanOfflineNotice = "অফলাইন - প্রাথমিক ফলাফল দেখাবে এবং পরে অটো সিঙ্ক হবে।"
    override val scanAnalyzingTitle = "পরীক্ষা হচ্ছে..."
    override val scanAnalyzingSubtitle = "রোগ ও করণীয় তৈরি হচ্ছে..."
    override val scanPhotoPlaceholder = "দিনের আলোতে পরিষ্কার ছবি দিন"
    override val scanRetry = "আবার চেষ্টা করুন"
    override val scanSavedBadge = "ইতিহাসে সংরক্ষিত"
    override val scanNewScan = "নতুন ছবি পরীক্ষা"
    override val scanPhotoPromptTitle = "পাতার পরিষ্কার ছবি দিন"
    override val scanOptionalDetailsTitle = "বাড়তি তথ্য (ঐচ্ছিক)"
    override val scanOptionalDetailsEmpty = "খামার, জাত বা নোট যোগ করুন"
    override val scanOptionalFarmLabel = "খামার"
    override val scanCropLabel = "ফসল"
    override val voiceInputContentDesc = "ভয়েস ইনপুট"
    override val voiceDialogPrompt = "বাংলা বা ইংরেজিতে বলুন..."
    override val voiceOfflineFallbackTip = "কীবোর্ডের মাইক চাপুন বা টাইপ করুন।"
    override val offlineTriageTitle = "প্রাথমিক অফলাইন ফলাফল"
    override val offlineRoughCheckBadge = "প্রাথমিক ধারণা (অফলাইন)"
    override val offlineExpandSignalsLabel = "পাতার রঙ ও ছবির সংকেত দেখুন"
    override val offlineTriageSubtitle = "পাতার রঙ অনুযায়ী প্রাথমিক যাচাই"
    override val offlineQueuedBadge = "অটো-সিঙ্কের জন্য জমা হয়েছে"
    override val offlineHealthyLikelyBadge = "গাছটি তুলনামূলক সুস্থ দেখাচ্ছে"
    override val offlineAutoSwitchHint = "অনলাইনে এলে অটো শনাক্ত হবে। এখনই গাইড দেখতে \"ফসল বাছুন\" ব্যবহার করুন।"
    override val offlineMetricsTitle = "পাতার রঙ বিশ্লেষণ"
    override val offlineMetricGreen = "সবুজ"
    override val offlineMetricYellow = "হলুদ"
    override val offlineMetricDark = "বাদামি দাগ"
    override val offlineMetricWhite = "সাদা ছোপ"
    override val offlineLowLightHint = "আলো কম - দিনের আলোতে ছবি তুললে আরও নির্ভুল হবে।"
    override val offlineSymptomFilterLabel = "লক্ষণ অনুযায়ী বাছুন"
    override val symptomDarkSpots = "বাদামি দাগ"
    override val symptomYellowing = "পাতা হলুদ"
    override val symptomWhiteMold = "সাদা ছোপ"
    override val symptomLeafCurl = "কোঁকড়ানো"
    override val offlineMatchedGuidesTitle = "সম্ভাব্য রোগ ও করণীয়"
    override val offlineWillAutoSyncNote = "ইন্টারনেট এলেই চূড়ান্ত রিপোর্ট ইতিহাসে সেভ হবে।"
    override val offlineConfidenceFmt = "নিশ্চয়তা: %d%%"
    override val offlineMetricCurl = "কোঁকড়ানো"
    override val offlineMetricWilting = "ম্লান ভাব"
    override val offlinePrimaryMatchTitle = "প্রাথমিক রোগ শনাক্তকরণ"
    override val offlineAlternativeMatchesTitle = "অন্যান্য সম্ভাব্য রোগ"
    override val offlineImmediateActionsLabel = "তাৎক্ষণিক করণীয়"
    override val offlinePossibleCauseLabel = "সম্ভাব্য কারণ"
    override val offlineAlsoPossibleFmt = "আরও সম্ভাব্য: %s"
    override val offlineLowConfidenceBanner = "নিশ্চয়তা কম - নিশ্চিত হতে নিচের প্রশ্নগুলোর উত্তর দিন"
    override val offlineQuestionnaireTitle = "সংক্ষিপ্ত প্রশ্ন"
    override val offlineQuestionnaireSubtitle = "আরও নিখুঁত ফলাফল পেতে উত্তর দিন।"
    override val offlineQuestionYellowing = "পাতা কি হলুদ হচ্ছে?"
    override val offlineQuestionDarkSpots = "পাতায় বা ফলে বাদামি/কালো দাগ আছে?"
    override val offlineQuestionLeafCurl = "পাতা কি কুঁকড়ে যাচ্ছে?"
    override val offlineQuestionWhiteCoating = "পাতার ওপর সাদা গুঁড়ো দেখা যাচ্ছে?"
    override val offlineQuestionWilting = "গাছ বা ডগা কি নেতিয়ে পড়ছে?"
    override val offlineAnswerYes = "হ্যাঁ"
    override val offlineAnswerNo = "না"
    override val offlineAnswerUnsure = "জানি না"
    override val offlineSetReminderBtn = "যত্নের রিমাইন্ডার সেট করুন"
    override val offlineAutoDetectedCropFmt = "সম্ভাব্য ফসল: %s"
    override val offlineDetectedCropApplyBtn = "গাইড দেখুন"
    override val resultPlantOverviewTitle = "উদ্ভিদ পরিচিতি"
    override val resultConfidence = "নিশ্চয়তা"
    override val resultStatusHealthy = "সুস্থ"
    override val resultStatusMild = "হালকা"
    override val resultStatusSevere = "জরুরি"
    override val resultSymptomsTitle = "লক্ষণ"
    override val resultActionsTitle = "তাৎক্ষণিক করণীয়"
    override val resultPreventionTitle = "প্রতিরোধ"
    override val resultAgronomistTitle = "কৃষি পরামর্শ"
    override val resultAgronomistDefault = "রোগ দ্রুত ছড়ালে উপজেলা কৃষি অফিসে যোগাযোগ করুন।"
    override val resultDisclaimer = "প্রাথমিক পরামর্শ - বালাইনাশক ব্যবহারের আগে কৃষি কর্মকর্তার পরামর্শ নিন।"
    override val resultLowTrustHeaderTitle = "স্পষ্ট ফল পাওয়া যায়নি - আবার ছবি তুলুন"
    override val resultSafetyLine = "ওষুধের লেবেল পড়ুন, সুরক্ষা পোশাক পরুন, শিশু ও জলাশয় থেকে দূরে রাখুন এবং কাটার আগে অপেক্ষার সময় মানুন।"
    override val resultMoreDetailsToggle = "আরো তথ্য (লক্ষণ, প্রতিরোধ ও গাছের বিবরণ)"
    override val resultSevereConsultOfficer = "সমস্যা গুরুতর - যাচাই ছাড়া স্প্রে দেবেন না, দ্রুত নিকটস্থ কৃষি কর্মকর্তার সাথে কথা বলুন।"
    override val resultAskFollowUpTitle = "আরও প্রশ্ন করুন"
    override val resultAskPlaceholder = "যেমন: জৈব উপায় কী?"
    override val resultSendQuestion = "পাঠান"
    override val resultQuickQ1 = "জৈব চিকিৎসা কী?"
    override val resultQuickQ2 = "ছড়ানো কীভাবে আটকাব?"
    override val historyTitle = "পরীক্ষার ইতিহাস"
    override val historySearchHint = "ফসল বা রোগ খুঁজুন..."
    override val historyCountFmt = "%dটি ফলাফল"
    override val historyFilterAll = "সব"
    override val historyFilterReminders = "রিমাইন্ডার"
    override val historyActiveReminderBadgeFmt = "রিমাইন্ডার: %s"
    override val historyEmptyTitle = "কোনো পরীক্ষা নেই"
    override val historyEmptySubtitle = "ফসল পরীক্ষার ফলাফল এখানে জমা থাকবে।"
    override val historyFilterEmptyTitle = "কোনো মিল পাওয়া যায়নি"
    override val historyFilterEmptySubtitle = "অন্য ফিল্টার বেছে নিন বা সার্চ মুছে দেখুন।"
    override val historyClearFiltersBtn = "সব দেখুন"
    override val historySelectPromptTitle = "বাম দিক থেকে একটি পরীক্ষা বেছে নিন"
    override val historySelectPromptSubtitle = "বিস্তারিত ফলাফল ও করণীয় এখানে দেখতে পাবেন।"
    override val historyStartScanBtn = "পরীক্ষা শুরু করুন"
    override val historyDeleteConfirmTitle = "রেকর্ড মুছবেন?"
    override val historyDeleteConfirmBody = "এই তথ্য স্থায়ীভাবে মুছে যাবে।"
    override val delete = "মুছুন"
    override val close = "বন্ধ"
    override val tabMyFarms = "আমার খামার"
    override val tabDiseaseGuide = "রোগ পরিচিতি"
    override val farmAddButton = "নতুন খামার"
    override val farmEmptyTitle = "কোনো খামার নেই"
    override val farmEmptySubtitle = "জমি যোগ করলে হিসাব রাখা সহজ হবে।"
    override val farmDialogAddTitle = "নতুন খামার"
    override val farmDialogEditTitle = "খামার সম্পাদনা"
    override val farmNameLabel = "খামারের নাম"
    override val farmNameHint = "যেমন: উত্তর পাড়ার ধান জমি"
    override val farmLocationLabel = "এলাকা / উপজেলা"
    override val farmLocationHint = "যেমন: মধুপুর, টাঙ্গাইল"
    override val farmCropLabel = "প্রধান ফসল"
    override val farmPlotsLabel = "প্লট সংখ্যা"
    override val farmNotesLabel = "নোট (ঐচ্ছিক)"
    override val farmSaveButton = "সংরক্ষণ"
    override val farmPlotsUnit = "টি প্লট"
    override val farmNameRequiredError = "খামারের নাম লিখুন।"
    override val farmCountFmt = "%dটি খামার"
    override val farmScanCountFmt = "%dটি পরীক্ষা"
    override val farmNoScansYet = "এখনো পরীক্ষা নেই"
    override val farmDeleteConfirmTitle = "খামার মুছবেন?"
    override val farmDeleteConfirmBodyFmt = "%s তালিকা থেকে মুছে যাবে। আগের পরীক্ষাগুলো ইতিহাসে থাকবে।"
    override val farmsSupportingPaneTitle = "তুলনা ও কাছের সেবা"
    override val guideSubtitle = "২৮+ ফসল ও বাগানের রোগ (অফলাইন)"
    override val guideSearchPlaceholder = "রোগ বা ফসল খুঁজুন..."
    override val guideFilterAllCrops = "সব"
    override val guideNoMatches = "কোনো রোগ পাওয়া যায়নি।"
    override val guideCountFmt = "%dটি রোগের গাইড"
    override val guideClearFiltersBtn = "সব দেখুন"
    override val guideMoreDetailsLabel = "কারণ, প্রতিরোধ ও কাছের সেবা"
    override val guideSymptomsLabel = "লক্ষণ"
    override val guideControlLabel = "করণীয়"
    override val scanPhotoSavedServerBadge = "সার্ভারে সংরক্ষিত"
    override val notificationChannelName = "ছবি সিঙ্ক ও ফলাফল"
    override val notificationChannelDesc = "অফলাইন ছবির এআই বিশ্লেষণ শেষ হলে নোটিফিকেশন পাঠায়।"
    override val notificationSingleTitle = "পরীক্ষা সম্পন্ন • %s"
    override val notificationMultiTitle = "%dটি ফলাফল প্রস্তুত"
    override val notificationTapToView = "বিস্তারিত ও নিকটস্থ দোকান দেখতে ট্যাপ করুন।"
    override val enableSyncAlertsButton = "সিঙ্ক অ্যালার্ট চালু"
    override val syncAlertsActiveBadge = "সিঙ্ক অ্যালার্ট চালু"
    override val locationStepTitle = "নিকটস্থ দোকান ও অফিস (GPS)"
    override val locationActiveLabel = "লোকেশন চালু"
    override val locationPermissionPrompt = "আশপাশের সমাধান ও দোকান দেখতে লোকেশন চালু করুন।"
    override val locationPermissionEnableBtn = "লোকেশন চালু করুন"
    override val locationPermissionFallbackHint = "খামারের এলাকা ব্যবহার করা হবে।"
    override val nearbyCardTitle = "নিকটস্থ সমাধান ও দোকান"
    override val nearbyLocationAreaLabel = "এলাকা"
    override val nearbyAdvisoryLabel = "পরামর্শ"
    override val nearbyAgroSupplyTitle = "কাছের কৃষি দোকান ও অফিস"
    override val nearbyAgroNoneMapped = "১২ কিমির মধ্যে ম্যাপে কোনো দোকান নেই - নিচের Maps-এ খুঁজুন।"
    override val nearbyFindAgroMapsBtn = "কৃষি দোকান (Maps)"
    override val nearbyFindDaeMapsBtn = "কৃষি অফিস (Maps)"
    override val nearbyDefaultAdvisoryFallback = "নিকটস্থ অনুমোদিত কৃষি ডিলার বা উপজেলা কৃষি অফিসের পরামর্শ নিন।"
    override val nearbyBangladeshAreaFallback = "বর্তমান এলাকা"
    override val openInMapsLabel = "Maps"
    override val guidePossibleCauseTitle = "সম্ভাব্য কারণ"
    override val guidePreventionTitle = "প্রতিরোধ"
    override val guideScanThisCropBtn = "এই ফসল পরীক্ষা করুন"
    override val translatingResultLabel = "অনুবাদ হচ্ছে..."
    override val actionSetCareReminder = "রিমাইন্ডার"
    override val actionMarkTreated = "চিকিৎসা শুরু করুন"
    override val treatmentStartedBadgeFmt = "চিকিৎসা শুরু: %s"
    override val treatmentStartedSuccessMsg = "চিকিৎসা শুরু সংরক্ষিত।"
    override val beforeAfterTitle = "আগের ও পরের তুলনা"
    override val beforeAfterModeActual = "আসল পরবর্তী"
    override val beforeAfterModeExpected = "সম্ভাব্য (AI)"
    override val recoveryProbabilityLabel = "সুস্থতার হার"
    override val beforeLabel = "আগের"
    override val afterFollowUpLabel = "পরবর্তী"
    override val beforeAfterAddPhotoBtn = "+ ছবি যোগ করুন"
    override val beforeAfterAddAfterHint = "+ পরবর্তী ছবি"
    override val beforeAfterRemovePhotoBtn = "মুছুন"
    override val beforeAfterChooseSourceTitle = "পরবর্তী ছবি"
    override val beforeAfterComparingLabel = "তুলনা হচ্ছে..."
    override val beforeAfterDifferencesTitle = "পরিবর্তন"
    override val beforeAfterExpectedUnavailableSpark = "ফ্রি Spark প্ল্যানে AI ছবি তৈরি চালু নয়। 'আসল পরবর্তী' ব্যবহার করুন।"
    override val beforeAfterOfflineCompareHint = "ছবি যোগ হয়েছে। তুলনা করতে অনলাইনে আসুন।"
    override val beforeAfterNoOriginalHint = "মূল ছবি না থাকায় তুলনা করা যায়নি।"
    override val beforeAfterLoadError = "ছবি পড়া যায়নি। আবার চেষ্টা করুন।"
    override val beforeAfterPickScanHint = "একটি পরীক্ষা বেছে নিন, ফসল কতটা সেরে উঠেছে দেখুন।"
    override val beforeAfterEmptyHint = "তুলনা করার মতো কোনো পরীক্ষা নেই। আগে ফসল পরীক্ষা করুন, তারপর এখানে ফলো-আপ ছবি যোগ করুন।"
    override val beforeAfterEmptyCta = "ফসল পরীক্ষা করুন"
    override val takeFollowUpScanBtn = "ফলো-আপ পরীক্ষা"
    override val noFollowUpYetDesc = "পরবর্তী ছবি যোগ করুন।"
    override val followUpBannerTitle = "ফলো-আপ পরীক্ষা"
    override val followUpBannerDescFmt = "পূর্বের পরীক্ষা: %s"
    override val followUpBannerClear = "বাতিল"
    override val tapToViewFollowUpHint = "বিস্তারিত"
    override val reminderDialogTitle = "যত্নের রিমাইন্ডার"
    override val reminderQuickPresetsLabel = "দ্রুত সময়"
    override val reminderPresetTomorrowMorning = "আগামীকাল ৮টা"
    override val reminderPresetIn3Days = "৩ দিন পর"
    override val reminderPresetIn1Week = "১ সপ্তাহ পর"
    override val reminderDateLabel = "তারিখ"
    override val reminderTimeLabel = "সময়"
    override val reminderRepeatLabel = "পুনরাবৃত্তি"
    override val reminderRepeatOnce = "একবার"
    override val reminderRepeatDaily = "প্রতিদিন"
    override val reminderRepeatEvery3Days = "৩ দিন পর পর"
    override val reminderRepeatWeekly = "সাপ্তাহিক"
    override val reminderRepeatCustom = "নিজস্ব"
    override val reminderRepeatCustomFmt = "প্রতি %d দিনে"
    override val reminderCustomDaysLabel = "দিন (১-৯০)"
    override val reminderNoteLabel = "নোট (ঐচ্ছিক)"
    override val reminderNoteHint = "যেমন: স্প্রে বা সার..."
    override val reminderSaveButton = "সেভ করুন"
    override val reminderFutureError = "ভবিষ্যতের সময় বেছে নিন।"
    override val reminderCustomDaysError = "১ থেকে ৯০ দিনের মধ্যে লিখুন।"
    override val reminderScheduledMsg = "রিমাইন্ডার সেভ হয়েছে।"
    override val reminderDoneMsg = "সম্পন্ন হয়েছে।"
    override val reminderSnoozedMsg = "১ ঘণ্টা স্নুজ করা হয়েছে।"
    override val reminderDeletedMsg = "রিমাইন্ডার মুছে ফেলা হয়েছে।"
    override val homeRemindersTitle = "আসন্ন রিমাইন্ডার"
    override val homeRemindersAddBtn = "যোগ করুন"
    override val homeRemindersEmptyTitle = "কোনো রিমাইন্ডার নেই"
    override val homeRemindersEmptyDesc = "স্প্রে বা ফলো-আপ পরীক্ষার সময় সেট করুন।"
    override val reminderPickerDialogTitle = "রিমাইন্ডার বাছুন"
    override val reminderPickerGeneralCare = "সাধারণ পরিচর্যা"
    override val reminderPickerGeneralCrop = "খামার যত্ন"
    override val nearbyCachedOfflineTitle = "সংরক্ষিত কৃষি দোকান"
    override val nearbyCachedAtFmt = "সংরক্ষিত: %s"
    override val nearbyCachedEmptyDesc = "অনলাইনে স্ক্যান করলে কাছের দোকান সেভ থাকবে।"
    override val reminderSnoozedBadge = "স্নুজড"
    override val reminderDueNowBadge = "এখন সময়"
    override val reminderActionDone = "সম্পন্ন"
    override val reminderActionSnooze = "১ ঘণ্টা পর"
    override val reminderExactAlarmPrompt = "ঠিক সময়ে অ্যালার্টের জন্য অ্যালার্ম অনুমতি দিন।"
    override val reminderExactAlarmEnableBtn = "অনুমতি দিন"
    override val reminderNotifChannelName = "যত্নের রিমাইন্ডার"
    override val reminderNotifChannelDesc = "নির্ধারিত সময়ে ফসল যত্নের অ্যালার্ট পাঠায়।"
    override val reminderNotifTitleFmt = "যত্নের সময় • %s"
    override val reminderNotifDefaultBodyFmt = "%s - চিকিৎসা বা ফলো-আপের সময় হয়েছে।"
    override val topBarMoreOptionsDesc = "আরও অপশন"
    override val menuNearbyShops = "নিকটস্থ দোকান ও কৃষি অফিস"
    override val menuReminders = "রিমাইন্ডার"
    override val menuThemeAndColors = "থিম ও রঙ"
    override val themeCustomizeContentDesc = "থিম ও রঙ"
    override val themeDialogTitle = "থিম ও রঙ"
    override val themeDialogSubtitle = "অ্যাপের আলো, লেখার আকার ও রঙের প্যালেট বেছে নিন"
    override val themeBackDesc = "ফিরে যান"
    override val themeFollowSystemTitle = "সিস্টেম অনুসরণ করুন"
    override val themeFollowSystemDesc = "ফোনের লাইট বা ডার্ক মোড অনুযায়ী বদলাবে"
    override val themeBrightnessLabel = "থিম মোড"
    override val themeBrightnessModeSubtitle = "লাইট, ডার্ক বা সময়ভিত্তিক অটো বেছে নিন"
    override val themeBrightnessSystem = "অটো"
    override val themeBrightnessAuto = "অটো"
    override val themeBrightnessAutoHint = "সন্ধ্যা ৬:০০টা থেকে সকাল ৬:০০টা পর্যন্ত ডার্ক, বাকি সময় লাইট"
    override val themeBrightnessLight = "লাইট"
    override val themeBrightnessDark = "ডার্ক"
    override val themeColorPaletteLabel = "রঙের প্যালেট"
    override val themePresetBotanical = "বোটানিক্যাল"
    override val themePresetOcean = "ওশান"
    override val themePresetAmber = "অ্যাম্বার"
    override val themePresetBerry = "বেরি"
    override val themePresetViolet = "ভায়োলেট"
    override val themePresetSlate = "স্লেট"
    override val themePresetRed = "লাল"
    override val themePresetGreen = "সবুজ"
    override val themePresetTeal = "টিল"
    override val themePresetIndigo = "ইন্ডিগো"
    override val themePresetPink = "গোলাপি"
    override val themePresetYellow = "হলুদ"
    override val themeMoreColorsTitle = "আরও রঙের অপশন"
    override val themeMoreColorsDesc = "অতিরিক্ত রঙ, কাস্টম পিকার, ওয়ালপেপার ও ছবি"
    override val themeAdditionalColorsLabel = "অতিরিক্ত রঙ"
    override val themeCustomColorLabel = "কাস্টম রঙ"
    override val themeCustomHueLabel = "রঙের মাত্রা"
    override val themeCustomHexLabel = "হেক্স কোড"
    override val themeCustomHexApplyBtn = "প্রয়োগ"
    override val themeCustomHexError = "#1F6FB2 এর মতো ৬ সংখ্যার হেক্স কোড দিন"
    override val themePreviewTitle = "লাইভ প্রিভিউ"
    override val themePreviewSubtitle = "সুস্থ, হালকা ও মারাত্মক ব্যাজের রঙ স্থির থাকে"
    override val themeWallpaperApiUnavailable = "ওয়ালপেপার রঙের জন্য অ্যান্ড্রয়েড ৮.১ বা নতুন সংস্করণ প্রয়োজন।"
    override val themeModeSageTitle = "বোটানিক্যাল (ডিফল্ট)"
    override val themeModeSageDesc = "মূল ডিজাইনের হালকা বোটানিক্যাল সবুজ রঙ"
    override val themeModeSystemWallpaperTitle = "ওয়ালপেপার থেকে"
    override val themeModeSystemWallpaperDesc = "ফোনের ওয়ালপেপার বদলালে অ্যাপের রঙও নিজে থেকে বদলে যায়।"
    override val themeModeSystemWallpaperEmpty = "এই ফোন অ্যাপকে ওয়ালপেপারের রঙ দেয় না। এর বদলে একটি ছবি বেছে নিন।"
    override val themePickWallpaperBtn = "ছবি থেকে রঙ নিন"
    override val themePickPhotoTitle = "ছবি থেকে"
    override val themePickPhotoDesc = "গ্যালারি থেকে যেকোনো ছবি বেছে নিন।"
    override val themeExtractedSwatchesLabel = "ছবি থেকে নেওয়া রঙ"
    override val themeDoneBtn = "সম্পন্ন"
    override val reminderBarNoReminder = "কোনো রিমাইন্ডার নেই"
    override val reminderBarNextFmt = "পরবর্তী: %s"
    override val reminderBarSetOrEdit = "সেট / পরিবর্তন"
    override val reminderSetterHeader = "যত্নের রিমাইন্ডার সেট করুন"
    override val reminderSetterEditHeader = "রিমাইন্ডার সম্পাদনা করুন"
    override val reminderDateToday = "আজ"
    override val reminderDateTomorrow = "আগামীকাল"
    override val reminderDatePick = "তারিখ বাছুন"
    override val reminderPreviousLabel = "পূর্বের রিমাইন্ডার থেকে নিন"
    override val reminderHubTitle = "রিমাইন্ডার হাব"
    override val reminderHubIconDesc = "রিমাইন্ডার হাব খুলুন"
    override val reminderHubFilterUpcoming = "আসন্ন"
    override val reminderHubFilterCompleted = "সম্পন্ন"
    override val reminderHubFilterAll = "সব"
    override val reminderHubEmptyCompleted = "কোনো সম্পন্ন রিমাইন্ডার নেই"
    override val reminderHubTapEditHint = "সম্পাদনা করতে ট্যাপ করুন • ডানে সম্পন্ন • বামে মুছুন"
    override val reminderHubViewScanBtn = "স্ক্যান দেখুন"
    override val reminderHubEditBtn = "সম্পাদনা"
    override val reminderCompletedBadge = "সম্পন্ন"
    override val reminderUpdatedMsg = "রিমাইন্ডার আপডেট হয়েছে।"
    override val nearbyScreenTitle = "নিকটস্থ কৃষি সেবা"
    override val nearbyTopBarContentDesc = "নিকটস্থ দোকান ও ম্যাপ"
    override val nearbyHomeCardTitle = "নিকটস্থ দোকান ও কৃষি অফিস"
    override val nearbyHomeCardSubtitle = "কীটনাশক, বীজ, বাজার ও কৃষি অফিস ম্যাপে দেখুন"
    override val nearbyHomeCardCta = "ম্যাপ ও তালিকা দেখুন"
    override val nearbyViewAllMapBtn = "ম্যাপে সব দেখুন"
    override val nearbyViewMapTab = "ম্যাপ"
    override val nearbyViewListTab = "তালিকা"
    override val nearbyRefreshContentDesc = "রিফ্রেশ করুন"
    override val nearbyFilterAll = "সব"
    override val nearbyFilterPesticide = "কীটনাশক"
    override val nearbyFilterSeed = "বীজ"
    override val nearbyFilterKrishiOffice = "কৃষি অফিস"
    override val nearbyFilterMarket = "বাজার"
    override val nearbyDistanceRadiusLabel = "দূরত্ব:"
    override val nearbyDistanceKmFmt = "%d কিমি"
    override val nearbyOpenGoogleMapsBtn = "Google Maps-এ খুলুন"
    override val nearbyNavigateBtn = "দিকনির্দেশনা"
    override val nearbyCallBtn = "কল করুন"
    override val nearbyAddressLabel = "ঠিকানা"
    override val nearbyPhoneLabel = "ফোন"
    override val nearbyApproxLocationBanner = "লোকেশন নির্ভুলতা কম - খোলা জায়গায় যান বা রিফ্রেশ করুন।"
    override val nearbyGpsOffBanner = "ফোনের GPS / লোকেশন বন্ধ আছে। সঠিক ফলের জন্য চালু করুন।"
    override val nearbyTurnOnGpsBtn = "GPS চালু করুন"
    override val nearbyApproxPermissionBanner = "অ্যাপের অনুমতিতে আনুমানিক লোকেশন দেওয়া আছে - নিখুঁত লোকেশন দিন।"
    override val nearbyAllowPreciseBtn = "নিখুঁত অনুমতি"
    override val nearbyWeakGpsSignalBanner = "ভেতরে GPS সিগন্যাল দুর্বল - খোলা জায়গায় যান বা রিফ্রেশ করুন।"
    override val nearbyRefreshGpsBtn = "রিফ্রেশ"
    override val nearbyPermissionRequiredTitle = "কাছের কৃষি সেবা খুঁজতে লোকেশন প্রয়োজন"
    override val nearbyPermissionRequiredDesc = "আপনার এলাকার কীটনাশক, বীজের দোকান ও কৃষি অফিস দেখতে অনুমতি দিন।"
    override val nearbyAllowLocationBtn = "লোকেশন অনুমতি দিন"
    override val nearbyEmptyFilterTitle = "এই দূরত্বে কিছু পাওয়া যায়নি"
    override val nearbyEmptyFilterDesc = "দূরত্ব বাড়িয়ে দেখুন বা Google Maps-এ সরাসরি খুঁজুন।"
    override val nearbyOfflineCacheNotice = "সংরক্ষিত অফলাইন তালিকা দেখানো হচ্ছে।"
    override val nearbyYouAreHere = "আপনার অবস্থান"
    override val nearbyPlacesCountFmt = "%dটি স্থান"
    override val nearbyZoomInDesc = "ম্যাপ বড় করুন"
    override val nearbyZoomOutDesc = "ম্যাপ ছোট করুন"
    override val nearbyRecenterDesc = "আমার অবস্থানে যান"
    override val nearbyViewOnMapsBtn = "Google Maps-এ পিন"
    override val nearbyLiveMapBadge = "ইন্টারঅ্যাক্টিভ ম্যাপ"
    override val nearbyOsmAttributionLabel = "© OpenStreetMap অবদানকারীবৃন্দ"
    override val nearbyOsmAttributionContentDesc = "OpenStreetMap কপিরাইট ও লাইসেন্স দেখুন"
    override val nearbyOsmReportIssueLabel = "ম্যাপ ভুল জানান"
    override val nearbyResetFiltersBtn = "সব দেখুন (১৫ কিমি)"
    override val nearbyExpandedListTitle = "কাছের তালিকা"
    override val nearbyTilesUnavailableNotice = "ম্যাপ টাইলস লোড হচ্ছে না - ভেক্টর গ্রিড ও পিন চালু আছে"
    override val nearbyFallbackDirectoryBanner = "dae.gov.bd-এ আপনার উপজেলা কৃষি অফিস খুঁজুন"
    override val nearbyFallbackBadge = "অফলাইন রেফারেন্স (DAE যাচাই প্রয়োজন)"
    override val trustLevelHighLabel = "নিশ্চিত ফলাফল"
    override val trustLevelMediumLabel = "সম্ভাব্য ফলাফল"
    override val trustLevelLowLabel = "অনিশ্চিত - যাচাই করুন"
    override val trustLevelRetakeLabel = "নতুন ছবি প্রয়োজন"
    override val trustLevelPreliminaryLabel = "প্রাথমিক (অফলাইন)"
    override val retakeCardTitle = "ছবি স্পষ্ট নয় - আবার তুলুন"
    override val retakeCardActionBtn = "নতুন ছবি তুলুন"
    override val imageIssueBlurryTip = "ছবি ঝাপসা এসেছে। হাত স্থির রেখে আক্রান্ত পাতা বা ফলের কাছ থেকে স্পষ্ট ছবি তুলুন।"
    override val imageIssueTooDarkTip = "আলো খুব কম। পরিষ্কার দিনের আলোতে ছবি তুললে রোগ সহজে ধরা পড়বে।"
    override val imageIssueTooFarTip = "গাছ অনেক দূরে আছে। আক্রান্ত পাতার কাছ থেকে ফ্রেম ভরে ছবি তুলুন।"
    override val imageIssueNotPlantTip = "ছবিতে ফসল বা গাছ স্পষ্ট বোঝা যাচ্ছে না। অনুগ্রহ করে ফসলের পাতা বা ফলের ছবি তুলুন।"
    override val imageIssueGlareTip = "কড়া রোদে ছবি ঝলসে গেছে। পাতার ওপর ছায়া ধরে আবার তুলুন।"
    override val candidateDiseasesTitle = "আরও সম্ভাব্য রোগ"
    override val candidateDiseasesLowTrustTitle = "সম্ভাব্য মিল (কম নিশ্চয়তা)"
    override val candidateDiseasesSubtitle = "নিশ্চিত হতে নিচের লক্ষণগুলোর সাথে মিলিয়ে দেখুন:"
    override val recommendedProductsTitle = "অনুমোদিত উপকরণ গাইড"
    override val recommendedProductsActiveIngredientLabel = "উপাদান:"
    override val recommendedProductsDoseLabel = "মাত্রা:"
    override val recommendedProductsWaitingPeriodLabel = "বিরতি (PHI):"
    override val recommendedProductsGearLabel = "সুরক্ষা সরঞ্জাম:"
    override val recommendedProductsMaxAppsFmt = "সর্বোচ্চ প্রয়োগ: %d বার"
    override val recommendedProductsReapplyFmt = "পুনঃপ্রয়োগ বিরতি: %d দিন"
    override val recommendedProductsSourceLabel = "তথ্যসূত্র:"
    override val recommendedProductsVerifyBadge = "কৃষি অফিসে যাচাই করুন"
    override val recommendedProductsDisclaimer = "স্প্রে করার আগে উপজেলা কৃষি অফিস বা অনুমোদিত ডিলারের সাথে সঠিক নাম ও মাত্রা যাচাই করুন।"
    override val themeTextSizeLabel = "লেখার আকার"
    override val themeTextSizeNormal = "স্বাভাবিক"
    override val themeTextSizeLarge = "বড়"
    override val themeTextSizeExtraLarge = "অতি বড়"
    override val homeTodayTitle = "আজকের কাজ"
    override val homeTodayDueFmt = "%dটি কাজ আজ বাকি"
    override val homeTodayActiveTreatmentFmt = "%dটি চিকিৎসা চলছে"
    override val homeTodayClearDesc = "সব ঠিক আছে। সপ্তাহে একবার পাতা পরীক্ষা করুন।"
    override val homeTodayFirstScanAction = "প্রথম ছবি তুলুন"
    override val homeTodayReviewRemindersAction = "কাজগুলো দেখুন"
    override val homeTodayAddFarmAction = "খামার যোগ করুন"
    override val homeWeatherRiskCheckLabel = "আবহাওয়া ঝুঁকি"
    override val homeWeatherRiskTodoStatus = "তথ্য দেখুন"
    override val homeWeatherRiskDisabledStatus = "বন্ধ"
    override val homeAddFirstFarmTitle = "প্রথম খামার যোগ করুন"
    override val homeAddFirstFarmDesc = "খামারের নাম ও ফসল যোগ করলে প্রতিটি জমির অবস্থা এক নজরে দেখা যাবে।"
    override val homeAddFirstFarmBtn = "খামার যোগ"
    override val homeFarmHealthTitle = "খামারের অবস্থা"
    override val homeFarmCountFmt = "%dটি খামার"
    override val homeHealthyCountFmt = "%dটি সুস্থ"
    override val homeAttentionCountFmt = "%dটি নজরে রাখুন"
    override val homeManageFarmsBtn = "খামার দেখুন"
    override val homeRemindersGroupToday = "আজ"
    override val homeRemindersGroupTomorrow = "আগামীকাল"
    override val homeRemindersGroupLater = "পরবর্তী"
    override val homeRemindersCompactEmpty = "চিকিৎসা বা পুনরায় পরীক্ষার রিমাইন্ডার দিন"
    override val actionShareDiagnosis = "শেয়ার করুন"
    override val shareDiagnosisChooserTitle = "পরামর্শ শেয়ার করুন"
    override val shareReportHeader = "সুস্থ ফসল - ফসল পরীক্ষার রিপোর্ট"
    override val shareReportCropLabel = "ফসল"
    override val shareReportDiseaseLabel = "সম্ভাব্য সমস্যা"
    override val shareReportStatusLabel = "অবস্থা"
    override val shareReportConfidenceLabel = "নিশ্চয়তা"
    override val shareReportSummaryLabel = "সারসংক্ষেপ"
    override val shareReportActionsLabel = "তাৎক্ষণিক করণীয়"
    override val shareReportProductsLabel = "যাচাইযোগ্য উপকরণ"
    override val shareReportSafetyFooter = "নিরাপত্তা সতর্কতা: প্রাথমিক পরামর্শ - যেকোনো বালাইনাশক ব্যবহারের আগে উপজেলা কৃষি অফিস বা অনুমোদিত ডিলারের সাথে সঠিক নাম, মাত্রা ও কাটার আগের বিরতি (PHI) যাচাই করুন।"
    override val shareOfflinePreliminaryNote = "প্রাথমিক অফলাইন যাচাই - অনলাইনে এলে চূড়ান্ত পরীক্ষা সম্পন্ন হবে।"
    override val feedbackCardTitle = "এই পরামর্শ কি কাজে এসেছে?"
    override val feedbackYesBtn = "হ্যাঁ, কাজে এসেছে"
    override val feedbackNoBtn = "না, ঠিক নয়"
    override val feedbackReasonPrompt = "কেন সহায়ক হয়নি? (ঐচ্ছিক)"
    override val feedbackReasonWrongCrop = "ফসল ভুল চিনেছে"
    override val feedbackReasonWrongDisease = "রোগটি আলাদা"
    override val feedbackReasonUnclearSteps = "করণীয় স্পষ্ট নয়"
    override val feedbackThanksTitle = "মতামতের জন্য ধন্যবাদ!"
    override val feedbackThanksPositiveDesc = "আপনার মতামত কৃষি পরামর্শ আরও নিখুঁত করতে সাহায্য করবে।"
    override val feedbackThanksNegativeDesc = "অনিশ্চিত হলে দিনের আলোতে পাতার কাছ থেকে স্পষ্ট ছবি তুলুন বা উপজেলা কৃষি অফিসের সাথে কথা বলুন।"
    override val weatherRiskDialogDesc = "আপনার এলাকার বর্তমান তাপমাত্রা, আর্দ্রতা, বাতাস ও বৃষ্টির পূর্বাভাস অনুযায়ী ফসলের ছত্রাক ও স্প্রে ঝুঁকি এখানে দেখানো হয়।"
    override val weatherRiskStatusOn = "লাইভ ফসল আবহাওয়া ও স্প্রে পরামর্শ চালু"
    override val weatherRiskStatusOff = "আবহাওয়া সতর্কতা সাময়িক বন্ধ আছে"
    override val loading = "লোড হচ্ছে..."
    override val errorGeneric = "সমস্যা হয়েছে। আবার চেষ্টা করুন।"
    override val cameraUnavailable = "ক্যামেরা পাওয়া যায়নি। গ্যালারি থেকে নিন।"
    override val scanBlurWarningTitle = "ছবি কিছুটা ঝাপসা হতে পারে"
    override val scanBlurWarningDesc = "আরও স্পষ্ট ফলাফলের জন্য হাত স্থির রেখে পাতার কাছ থেকে ছবি তুলুন, অথবা চাইলে এই ছবি দিয়েই পরীক্ষা করতে পারেন।"
    override val scanCheckingPlantLabel = "গাছ আছে কিনা যাচাই হচ্ছে..."
    override val scanPlantDetectedBadge = "গাছ শনাক্ত হয়েছে"
    override val scanNotPlantTitle = "গাছের ছবি নয়"
    override val scanNotPlantTitleDetectedFmt = "গাছের ছবি নয় (%s পাওয়া গেছে)"
    override val scanNotPlantDescGeneric = "অনুগ্রহ করে গাছের একটি স্পষ্ট ছবি তুলুন বা বাছাই করুন।"
    override val scanNotPlantDescDetectedFmt = "অনুগ্রহ করে গাছের একটি স্পষ্ট ছবি তুলুন বা বাছাই করুন।"
    override val scanNotPlantDismissBtn = "বাতিল"
    override val scanNotPlantTryAgainBtn = "আবার চেষ্টা"
    override val scanDailyCapWarningTitleFmt = "আজকের দৈনিক পরীক্ষা সীমা (%d/%d) পূর্ণ হয়েছে"
    override val scanDailyCapWarningDesc = "আপনি আজকের নিয়মিত পরীক্ষা সীমায় পৌঁছেছেন। জরুরি প্রয়োজনে এখনো পরীক্ষা করতে পারবেন, বা History থেকে আগের পরামর্শ দেখুন।"
    override val actionReadAloud = "শুনুন"
    override val actionStopReading = "থামান"
    override val resultWhatToDoNowTitle = "এখন যা করতে হবে"
    override val resultCauseTitle = "সম্ভাব্য কারণ"
    override val resultAskAgronomistBtn = "কৃষিবিদকে জিজ্ঞাসা করুন"
    override val scanStageCheckingQuality = "ছবির মান যাচাই হচ্ছে..."
    override val scanStageCheckingSpots = "পাতার দাগ পরীক্ষা হচ্ছে..."
    override val scanStageBuildingPlan = "চিকিৎসা পরিকল্পনা তৈরি হচ্ছে..."
    override val scanAnalyzingLeaveHint = "আপনি চাইলে অন্য স্ক্রিনে যেতে পারেন - পরীক্ষা শেষ হলে নোটিফিকেশন পাবেন।"
    override val historyGroupThisWeek = "এই সপ্তাহে"
    override val historyGroupEarlier = "আগের"
    override val retryButton = "আবার চেষ্টা করুন"
    override val farmOpenPlansFmt = "%dটি চলমান কাজ"
    override val farmRiskLow = "কম ঝুঁকি"
    override val farmRiskMedium = "মাঝারি ঝুঁকি"
    override val farmRiskHigh = "উচ্চ ঝুঁকি"
    override val recoveryTimelineTitle = "সুস্থতার ধাপ"
    override val nearbyBottomSheetPlacesTitle = "কাছাকাছি স্থানসমূহ"
    override val onboardingSkipBtn = "এড়িয়ে যান"
    override val onboardingNextBtn = "পরবর্তী"
    override val onboardingFinishBtn = "শুরু করুন"
    override val onboardingLangTitle = "আপনার ভাষা বেছে নিন"
    override val onboardingLangDesc = "যেকোনো সময় উপরের মেনু থেকে ভাষা পরিবর্তন করতে পারবেন।"
    override val onboardingPrefsTitle = "আপনার ফসল ও এলাকা"
    override val onboardingPrefsDesc = "সঠিক পরামর্শ পেতে প্রধান ফসল এবং জেলা বা উপজেলার নাম লিখুন।"
    override val onboardingDistrictLabel = "জেলা / উপজেলা"
    override val onboardingDistrictHint = "যেমন: বগুড়া সদর"
    override val onboardingCropsLabel = "প্রধান ফসল বাছুন (ঐচ্ছিক)"
    override val onboardingFarmTitle = "প্রথম খামার যোগ করুন (ঐচ্ছিক)"
    override val onboardingFarmDesc = "জমির পরীক্ষা, চিকিৎসা ও ঝুঁকি একসাথে দেখতে খামার যোগ করুন অথবা পরে যোগ করুন।"
    override val permCameraTitle = "ক্যামেরার অনুমতি প্রয়োজন"
    override val permCameraDesc = "আক্রান্ত পাতার কাছ থেকে স্পষ্ট ছবি তুলে দ্রুত রোগ নির্ণয় করতে ক্যামেরার অনুমতি প্রয়োজন।"
    override val permLocationTitle = "লোকেশন অনুমতি প্রয়োজন"
    override val permLocationDesc = "কাছাকাছি অনুমোদিত কৃষি দোকান ও উপজেলা কৃষি অফিস খুঁজে পেতে সাধারণ এলাকা প্রয়োজন।"
    override val permNotifTitle = "নোটিফিকেশন চালু করুন"
    override val permNotifDesc = "একবার অনুমতি দিলেই স্প্রে রিমাইন্ডার, কৃষি ফিডের ফসল/আবহাওয়া ঝুঁকি সতর্কতা ও স্ক্যান ফলাফল - সব নোটিফিকেশন স্বয়ংক্রিয়ভাবে চালু হবে।"
    override val permAllowBtn = "অনুমতি দিন"
    override val permNotNowBtn = "এখন নয়"
    override val notificationBackgroundScanTitleFmt = "%s পরীক্ষা সম্পন্ন হয়েছে"
    override val notificationBackgroundScanBody = "ফলাফল ও করণীয় দেখতে ট্যাপ করুন।"
    override val weatherLoadingLabel = "আবহাওয়া আনছে..."
    override val weatherUnavailableShort = "তথ্য পাওয়া যায়নি"
    override val weatherRiskLevelLow = "কম ঝুঁকি"
    override val weatherRiskLevelModerate = "মাঝারি ঝুঁকি"
    override val weatherRiskLevelHigh = "উচ্চ ঝুঁকি"
    override val weatherSpraySuitableLabel = "স্প্রে করার উপযুক্ত সময়"
    override val weatherSprayAvoidLabel = "এখন স্প্রে এড়িয়ে চলুন"
    override val weatherHumidityShortFmt = "%d%% আর্দ্রতা"
    override val weatherWindLabel = "বাতাস"
    override val weatherRainChanceLabel = "বৃষ্টির সম্ভাবনা"
    override val weatherRainAmountLabel = "বৃষ্টিপাত"
    override val weatherRainMmFmt = "%.1f মিমি"
    override val weatherWindMsFmt = "%.1f মি/সে"
    override val weatherFeelsLikeFmt = "অনুভূত %d°C"
    override val weatherForecast3DayTitle = "আগামী ৩ দিনের পূর্বাভাস"
    override val weatherRefreshBtn = "আপডেট করুন"
    override val weatherOfflineCacheHint = "সর্বশেষ সংরক্ষিত আবহাওয়া দেখানো হচ্ছে (অফলাইন)"
    override val weatherFetchFailedHint = "লাইভ আবহাওয়া আপডেট লোড করা যায়নি। ইন্টারনেট চালু রেখে 'আপডেট করুন' চাপুন।"
    override val weatherCondClear = "রোদ ও পরিষ্কার আকাশ"
    override val weatherCondPartlyCloudy = "আংশিক মেঘলা"
    override val weatherCondCloudy = "মেঘলা"
    override val weatherCondFog = "কুয়াশাচ্ছন্ন"
    override val weatherCondDrizzle = "গুঁড়ি গুঁড়ি বৃষ্টি"
    override val weatherCondRain = "বৃষ্টি"
    override val weatherCondHeavyRain = "ভারী বৃষ্টি"
    override val weatherCondSnow = "তুষারপাত / শিলাবৃষ্টি"
    override val weatherCondStorm = "বজ্রসহ বৃষ্টি"
    override val weatherAdviceHighRisk = "আর্দ্রতা বেশি বা বৃষ্টির সম্ভাবনা রয়েছে - ছত্রাক/ব্লাইট রোগের ঝুঁকি বেশি; বৃষ্টির মধ্যে স্প্রে করবেন না।"
    override val weatherAdviceModerateRisk = "আর্দ্রতা বা বাতাস মাঝারি - স্প্রে করলে সকাল বা পড়ন্ত বিকেলে বাতাস কম থাকলে করুন।"
    override val weatherAdviceLowRisk = "আবহাওয়া অনুকূল - বালাইনাশক বা পাতা পরীক্ষা করার ভালো সময়।"
    override val weatherChipLiveFmt = "%d°C • %s"
    override val weatherTodayLabel = "আজ"
    override val weatherTomorrowLabel = "আগামীকাল"
    override val loadMoreScansBtn = "আরও দেখুন"
    override val menuAccountAndData = "অ্যাকাউন্ট ও ডেটা"
    override val accountDeleteDialogTitle = "অ্যাকাউন্ট ও সব ডেটা মুছুন"
    override val accountDeleteDialogSummary = "এটি করলে এই অ্যাকাউন্টের সাথে যুক্ত আপনার সব ক্লাউড ও ডিভাইসের তথ্য স্থায়ীভাবে মুছে যাবে। এই কাজটি আর ফিরিয়ে আনা যাবে না।"
    override val accountDeleteDataList = "• আপনার Google অ্যাকাউন্ট সংযোগ (নাম, ইমেইল ও ইউজার আইডি)\n• সব খামারের তথ্য\n• ফসল পরীক্ষার ইতিহাস ও সংরক্ষিত ছবি\n• সব যত্নের রিমাইন্ডার, পরিকল্পনা ও মতামত\n• এই ডিভাইসের অফলাইন ক্যাশ ও সেটিংস"
    override val accountDeleteKeepLanguageNote = "দ্রষ্টব্য: আপনার পছন্দের ভাষা (বাংলা / English) এই ডিভাইসে অপরিবর্তিত থাকবে।"
    override val accountDeleteCheckboxLabel = "আমি বুঝেছি যে আমার সব ডেটা ও অ্যাকাউন্ট স্থায়ীভাবে মুছে যাবে"
    override val accountDeleteConfirmBtn = "স্থায়ীভাবে মুছুন"
    override val accountDeleteOfflineError = "অ্যাকাউন্ট ও ক্লাউড ডেটা মুছতে সক্রিয় ইন্টারনেট সংযোগ প্রয়োজন।"
    override val accountDeleteStepReauth = "নিরাপত্তার জন্য Google অ্যাকাউন্ট পুনরায় যাচাই করা হচ্ছে..."
    override val accountDeleteStepCloud = "ক্লাউডে থাকা খামার, ছবি, রিমাইন্ডার ও ইতিহাস মুছে ফেলা হচ্ছে..."
    override val accountDeleteStepLocal = "ডিভাইসের ক্যাশ, অ্যালার্ম ও পেন্ডিং সারি পরিষ্কার করা হচ্ছে..."
    override val accountDeleteStepAuth = "অ্যাকাউন্ট মুছে ফেলার চূড়ান্ত ধাপ সম্পন্ন হচ্ছে..."
    override val accountDeleteFailedHint = "মুছে ফেলা সম্পন্ন করা যায়নি। ইন্টারনেট সংযোগ ও Google সাইন-ইন যাচাই করে আবার চেষ্টা করুন।"
    override val growthStageSeedling = "চারা অবস্থা"
    override val growthStageVegetative = "বৃদ্ধির ধাপ"
    override val growthStageFlowering = "ফুল আসার সময়"
    override val growthStageFruiting = "ফল / দানা গঠনের ধাপ"
    override val growthStageMature = "পাকার / কাটার সময়"
    override val growthStageUnknown = "অজানা / সাধারণ"
    override val planStatusActive = "চলমান"
    override val planStatusImproving = "উন্নতি হচ্ছে"
    override val planStatusSame = "অপরিবর্তিত"
    override val planStatusWorse = "অবনতি হয়েছে"
    override val planStatusCompleted = "সম্পন্ন"
    override val treatmentPlanCardTitle = "চিকিৎসা পরিকল্পনা"
    override val treatmentPlanFollowUpDaysLabel = "ফলো-আপ ছবি:"
    override val treatmentPlanDayFmt = "দিন %d"
    override val treatmentPlanEditDaysBtn = "দিন বদলান"
    override val treatmentPlanDayOffsetFmt = "দিন %d"
    override val treatmentPlanTakeFollowUpBtn = "ফলো-আপ ছবি তুলুন"
    override val treatmentPlanWorseEscalateNotice = "পরপর ২ বার অবস্থা খারাপ দেখা গেছে - দ্রুত কৃষি কর্মকর্তার পরামর্শ নিন।"
    override val guidedCaptureTitle = "গাইডেড ক্যামেরা"
    override val guidedCaptureReady = "ভালো ফ্রেম - ছবি তোলার জন্য প্রস্তুত"
    override val guidedCaptureMoveCloser = "পাতার আরও কাছে নিন"
    override val guidedCaptureMoreLight = "আরও আলোতে ধরুন"
    override val guidedCaptureHoldSteady = "হাত স্থির রাখুন"
    override val guidedCaptureGhostHint = "আগের ছবির ছায়ার সাথে মিলিয়ে ফ্রেম করুন"
    override val guidedCaptureUseAnyway = "তবুও তুলুন"
    override val guidedCaptureShutterBtn = "ছবি তুলুন"
    override val guidedCaptureFallbackSystemBtn = "ফোন ক্যামেরা ব্যবহার করুন"
    override val ttsPauseBtn = "বিরতি"
    override val ttsResumeBtn = "চালিয়ে যান"
    override val ttsSpeedLabel = "গতি"
    override val ttsBanglaMissingTitle = "বাংলা ভয়েস ডেটা পাওয়া যায়নি"
    override val ttsBanglaMissingBody = "ফোনে বাংলা Text-to-Speech (TTS) ভয়েস ইনস্টল করা নেই। সেটিংস থেকে Google Speech Services-এ বাংলা (বাংলাদেশ) ভাষা ডাউনলোড করুন।"
    override val ttsOpenSettingsBtn = "TTS সেটিংস খুলুন"
    override val weatherAlertChannelName = "খামার আবহাওয়া সতর্কতা"
    override val weatherAlertChannelDesc = "মাঝারি বা উচ্চ রোগ ঝুঁকিপূর্ণ আবহাওয়ার দৈনিক সতর্কতা।"
    override val weatherAlertTitleFmt = "আবহাওয়া সতর্কতা: %s (%s)"
    override val weatherAlertBodyHint = "আর্দ্রতা বা বৃষ্টির কারণে রোগ ছড়ানোর ঝুঁকি রয়েছে। স্প্রে পরিকল্পনা ও পাতা যাচাই করুন।"
    override val weatherRiskHigh = "উচ্চ ঝুঁকি"
    override val weatherRiskModerate = "মাঝারি ঝুঁকি"
    override val weatherRiskLow = "কম ঝুঁকি"
    override val weatherAttributionText = "আবহাওয়ার তথ্য: MET Norway"
    override val weatherAlertsMuteLabel = "দৈনিক সতর্কতা মিউট"
    override val weatherAlertsMutedBadge = "মিউট"
    override val weatherLastUpdatedFmt = "আপডেট: %s"
    override val escalateSectionTitle = "বিশেষজ্ঞ সহায়তা"
    override val escalateCallKrishiCenterBtn = "কৃষি কল সেন্টারে কল (১৬১২৩)"
    override val escalateCallUpazilaOfficeFmt = "কল: %s"
    override val escalateServiceHoursNote = "অফিস সময় (সাধারণত সকাল ৯টা - বিকাল ৪টা / ১৬১২৩ সকাল ৭টা - রাত ৯টা) যাচাই করে কল করুন।"
    override val feedbackSelectCropLabel = "সঠিক ফসল বাছুন"
    override val feedbackSelectDiseaseLabel = "সঠিক রোগ বাছুন"
    override val feedbackNotSureOption = "নিশ্চিত নই"
    override val feedbackPhotoConsentCheckbox = "অ্যাপের মান উন্নয়নের জন্য আমার এই ছবি ব্যবহারের অনুমতি দিচ্ছি (ঐচ্ছিক)"
    override val feedbackSubmitBtn = "মতামত পাঠান"
    override val menuLocalUnits = "স্থানীয় একক ও স্প্রে মাপ"
    override val localUnitsDialogTitle = "স্থানীয় একক ও ডোজ সেটিংস"
    override val localUnitsAreaUnitLabel = "জমির মাপের একক"
    override val localUnitsBighaSizeLabel = "১ বিঘা = কত বর্গমিটার (ডিফল্ট ১৩৩৭.৮)"
    override val localUnitsDoseModeLabel = "ওষুধের মাত্রা দেখানোর ধরন"
    override val localUnitsDosePerLiter = "প্রতি লিটার পানি"
    override val localUnitsDosePerTank = "প্রতি স্প্রেয়ার ট্যাংক"
    override val localUnitsTankSizeLabel = "স্প্রেয়ার ট্যাংকের ধারণক্ষমতা (লিটার)"
    override val localUnitsVerifiedOnlyHint = "শুধু অনুমোদিত ও যাচাইকৃত পণ্যের মাত্রাই ট্যাংক অনুযায়ী দেখানো হয়।"
    override val timelineTrendBaseline = "শুরু"
    override val timelineTrendImproving = "উন্নতি"
    override val timelineTrendSame = "একই রকম"
    override val timelineTrendWorse = "অবনতি"
    override val timelineDeltaFmt = "%+d%%"
    override val farmGrowthStageLabel = "ফসলের বর্তমান ধাপ"
    override val farmAreaLabel = "জমির পরিমাণ (ঐচ্ছিক)"
    override val farmAreaValueHint = "যেমন: ২.৫"
    override val farmPlantingDateLabel = "রোপণ / বপন তারিখ"
    override val farmHarvestDateLabel = "সম্ভাব্য কাটার তারিখ"
    override val farmClearDateBtn = "মুছুন"
    override val farmPreHarvestConflictFmt = "সতর্কতা: ফসল কাটার মাত্র %d দিন বাকি, কিন্তু সক্রিয় চিকিৎসার অপেক্ষা সময় (PHI) %d দিন!"
    override val resultReadMoreGuideBtn = "গাইডে বিস্তারিত পড়ুন"
    override val guideSimilarDiseasesTitle = "অনুরূপ রোগ"
    override val duplicateScanTitle = "আপনি সম্প্রতি এই ছবিটি পরীক্ষা করেছেন"
    override val duplicateScanDesc = "গত ২৪ ঘণ্টার মধ্যে একই ফসলের খুব কাছাকাছি একটি ছবি ইতোমধ্যে পরীক্ষা করা হয়েছে। ডেটা বাঁচাতে আগের ফলাফলটি দেখুন অথবা নতুন করে স্ক্যান করুন।"
    override val duplicateScanViewResultBtn = "আগের ফলাফল দেখুন"
    override val duplicateScanAnywayBtn = "নতুন করে স্ক্যান করুন"
    override val recoveryEstimateLabel = "আনুমানিক"
    override val inAppUpdateAvailableTitle = "সুস্থ ফসলের নতুন আপডেট পাওয়া যাচ্ছে"
    override val inAppUpdateReadyTitle = "আপডেট ডাউনলোড হয়েছে - চালু করতে রিস্টার্ট করুন"
    override val inAppUpdateActionBtn = "আপডেট"
    override val inAppUpdateRestartBtn = "রিস্টার্ট"
    override val inAppUpdateDismissBtn = "পরে"
    override val menuPrivacyPolicy = "গোপনীয়তা নীতি"
    override val accountDeleteWebLinkBtn = "ওয়েবসাইটে অ্যাকাউন্ট মুছতে দেখুন"
    override val aiErrorServerBusy = "AI সার্ভারে এখন সাময়িকভাবে অতিরিক্ত চাপ রয়েছে। কয়েক সেকেন্ড পর আবার চেষ্টা করুন।"
    override val aiErrorTimeout = "AI সার্ভার সাড়া দিতে সময় বেশি নিচ্ছে। অনুগ্রহ করে আবার চেষ্টা করুন।"
    override val aiErrorQuotaExceeded = "AI সেবার দৈনিক সীমা আপাতত পূর্ণ হয়েছে। পরে চেষ্টা করুন অথবা অফলাইন গাইড দেখুন।"
    override val aiErrorContentBlocked = "নিরাপত্তা নীতিমালার কারণে এই ছবিটি বিশ্লেষণ করা যায়নি। অনুগ্রহ করে স্পষ্ট ফসলের পাতার ছবি তুলুন।"
    override val aiErrorResponseStopped = "AI বিশ্লেষণ মাঝপথে বন্ধ হয়ে গেছে। অনুগ্রহ করে আবার চেষ্টা করুন।"
    override val aiErrorPermissionOrConfig = "অনলাইন AI সেবা এখন অনুমতি বা সেটিংস সমস্যার কারণে পাওয়া যাচ্ছে না। আপনি অফলাইনেও প্রাথমিক পরীক্ষা করতে পারেন।"
    override val aiErrorUnsupportedRegion = "এই সার্ভার অঞ্চলে অনলাইন AI সেবা এখন চালু নেই।"
    override val aiErrorInvalidResponse = "AI সার্ভার থেকে সঠিক ফলাফল পাওয়া যায়নি। অনুগ্রহ করে আবার চেষ্টা করুন।"
    override val aiErrorSessionReset = "AI সংযোগ বিচ্ছিন্ন হয়েছে। অনুগ্রহ করে আবার চেষ্টা করুন।"
    override val aiErrorOnDeviceUnavailable = "এই ডিভাইসে অনলাইন-ছাড়া AI মডেল প্রস্তুত নয়। ইন্টারনেটে সংযুক্ত হয়ে চেষ্টা করুন।"
    override val aiErrorNetwork = "ইন্টারনেট সংযোগ দুর্বল বা বিচ্ছিন্ন। সংযোগ ঠিক করে আবার চেষ্টা করুন।"
    override val aiErrorUnexpectedTransient = "AI সেবায় সাময়িক ত্রুটি হয়েছে। আপনার ছবি রাখা আছে - আবার চেষ্টা করুন।"
    override val aiErrorOutOfMemory = "ছবিটি অনেক বড় হওয়ায় ফোনের মেমোরিতে সমস্যা হয়েছে। অনুগ্রহ করে আবার বাছাই করুন।"
    override val scanPhotoLoadError = "ছবিটি খোলা যায়নি। অনুগ্রহ করে অন্য ছবি বাছাই করুন বা নতুন ছবি তুলুন।"
    override val scanPhotoMemoryError = "ছবিটি প্রক্রিয়াকরণে ফোনের মেমোরি কম পড়েছে। ছোট বা স্পষ্ট ছবি ব্যবহার করুন।"
    override val scanSaveFailedTitle = "ফলাফল পাওয়া গেছে, কিন্তু ইতিহাসে সংরক্ষণ হয়নি"
    override val scanSavePermissionDeniedDesc = "ক্লাউড সার্ভারে সংরক্ষণের অনুমতি পাওয়া যায়নি (সার্ভার নিয়ম বা অ্যাকাউন্ট যাচাই প্রয়োজন)। আপনার রোগ নির্ণয় উপরে দেখানো হয়েছে।"
    override val scanSaveGenericDesc = "সার্ভারে পরীক্ষাটি সংরক্ষণ করা যায়নি, তবে ফলাফল নিচে রয়েছে। আবার সংরক্ষণের চেষ্টা করুন।"
    override val scanRetrySaveBtn = "আবার সংরক্ষণ করুন"
    override val scanSaveSuccessToast = "ইতিহাসে সংরক্ষিত হয়েছে।"
    override val debugLastErrorMenuTitle = "সর্বশেষ ত্রুটি (ডিবাগ)"
    override val debugLastErrorSheetTitle = "সর্বশেষ স্ক্যান ত্রুটি (ডিবাগ)"
    override val debugLastErrorEmpty = "এই সেশনে কোনো স্ক্যান ত্রুটি রেকর্ড হয়নি।"
    override val debugLastErrorClearBtn = "মুছুন"
    override val resultAskOfficerProduct = "কোন বালাইনাশক বা উপকরণ ব্যবহার করবেন তা আপনার নিকটস্থ কৃষি কর্মকর্তাকে জিজ্ঞাসা করুন"
    override val nearbyDaeWebsiteBtn = "dae.gov.bd খুলুন"
    override val weatherRiskEarlyEstimateLabel = "প্রাথমিক অনুমান"
    override val menuTermsOfUse = "ব্যবহারের শর্তাবলি"
    override val legalOfflineBadge = "অফলাইনেও পড়া যায়"
    override val legalDraftBadge = "খসড়া"
    override val legalOpenWebBtn = "ওয়েব পেজ খুলুন"
    override val legalEffectiveDateLabel = "কার্যকর তারিখ"
    override val legalVersionLabel = "সংস্করণ"
    override val legalEntityLabel = "পরিচালনাকারী"
    override val legalCloseBtn = "বন্ধ করুন"
    override val consentTitle = "স্বাগতম"
    override val consentSubtitle = "চালিয়ে যাওয়ার আগে ব্যবহারের শর্তাবলি ও গোপনীয়তা নীতিতে সম্মতি দিন। ফসলের ছবি AI দিয়ে বিশ্লেষণ করা হয়। ফলাফল শুধু দিকনির্দেশনা, পেশাদার পরামর্শ নয়।"
    override val consentSummaryHeading = "সহজ সারসংক্ষেপ"
    override val consentBulletCollect = "Google সাইন-ইন তথ্য (নাম, ইমেইল, ID), ফসলের ছবি, নোট, খামার ও রিমাইন্ডার এবং অনুমতি সাপেক্ষে সাধারণ এলাকা সংগ্রহ করা হয়।"
    override val consentBulletAiPhotos = "অনলাইন রোগ নির্ণয়ের জন্য ফসলের ছবি ও নোট Firebase AI Logic / Gemini-তে পাঠানো হয়; আবহাওয়া ও মানচিত্রে MET Norway ও OpenStreetMap ব্যবহৃত হয়।"
    override val consentBulletNotProfessional = "AI বা অফলাইন পরামর্শ পেশাদার কৃষি পরামর্শ নয় এবং ভুল হতে পারে - গুরুতর ক্ষেত্রে কৃষি কর্মকর্তা বা ১৬১২৩-এ যোগাযোগ করুন ও পণ্যের লেবেল মানুন।"
    override val consentBulletDiagnostics = "ক্র্যাশ রিপোর্ট ও ব্যবহারিক তথ্য ডিফল্টভাবে বন্ধ থাকে - কেবল নিচের ঐচ্ছিক অপশন চালু করলে তা পাঠানো হবে।"
    override val consentBulletDeleteAnytime = "যেকোনো সময় অ্যাপের \"অ্যাকাউন্ট ও ডেটা\" মেনু থেকে সব ক্লাউড ও ডিভাইসের তথ্য স্থায়ীভাবে মুছে ফেলতে পারবেন।"
    override val consentDocsHint = "সম্পূর্ণ বিবরণ পড়ুন (অফলাইনেও খোলা যায়):"
    override val consentAgreeCheckboxLabel = "আমি ব্যবহারের শর্তাবলি এবং গোপনীয়তা নীতি পড়েছি ও সম্মত আছি"
    override val consentAnalyticsToggleLabel = "অ্যাপ উন্নত করতে পরিচয়হীন ক্র্যাশ রিপোর্ট ও ব্যবহার তথ্য শেয়ার করুন"
    override val consentAnalyticsToggleSub = "ঐচ্ছিক - ছবি, নোট বা ব্যক্তিগত পরিচয় ছাড়াই ত্রুটি সমাধানে সাহায্য করে।"
    override val consentAcceptContinueBtn = "সম্মত হয়ে এগিয়ে যান"
    override val consentTermsLinkLabel = "ব্যবহারের শর্তাবলি"
    override val consentPrivacyLinkLabel = "গোপনীয়তা নীতি"
    override val consentDeclineBtn = "প্রত্যাখ্যান করুন"
    override val consentDeclineDialogTitle = "অ্যাপ ব্যবহার করতে সম্মতি প্রয়োজন"
    override val consentDeclineDialogBody = "ব্যবহারের শর্তাবলি ও গোপনীয়তা নীতিতে সম্মতি না দিলে সুস্থ ফসল ব্যবহার বা সাইন-ইন করা যাবে না।"
    override val consentReviewAgainBtn = "আবার দেখুন"
    override val consentExitAppBtn = "অ্যাপ বন্ধ করুন"
    override val menuTermsAndPrivacy = "শর্ত ও গোপনীয়তা"
    override val drawerOpenMenuDesc = "মেনু খুলুন"
    override val drawerLanguageTitle = "ভাষা"
    override val menuAbout = "অ্যাপ সম্পর্কে"
    override val syncNowDesc = "ডেটা সিঙ্ক করুন"
    override val drawerDefaultUserName = "কৃষক"
    override val termsPrivacyTitle = "শর্ত ও গোপনীয়তা সেটিংস"
    override val termsPrivacyAcceptedVersionFmt = "সম্মত সংস্করণ: v%d"
    override val termsPrivacyAcceptedDateFmt = "সম্মতির সময়: %s"
    override val termsPrivacyAnalyticsTitle = "ঐচ্ছিক ত্রুটি ও ব্যবহার বিশ্লেষণ"
    override val termsPrivacyWithdrawTitle = "সম্মতি প্রত্যাহার করবেন?"
    override val termsPrivacyWithdrawDesc = "আপনার অ্যাকাউন্ট ও সব ডেটা স্থায়ীভাবে মুছে ফেলবে।"
    override val termsPrivacyWithdrawBtn = "অ্যাকাউন্ট ও ডেটা মুছুন"
    override val fontLicensesBtn = "ফন্টের লাইসেন্স"
    override val fontLicensesDialogTitle = "ওপেন-সোর্স ফন্ট লাইসেন্স (SIL OFL 1.1)"
    override val fontLicensesKalpurushTitle = "Kalpurush (বাংলা)"
    override val fontLicensesGoogleSansFlexTitle = "Google Sans Flex (English)"
    override val aboutTitle = "অ্যাপ সম্পর্কে"
    override val aboutBackDesc = "ফিরে যান"
    override val aboutAccountSectionTitle = "অ্যাকাউন্ট"
    override val aboutFarmsSectionTitle = "আমার খামার"
    override val aboutTotalFarmsLabel = "মোট খামার"
    override val aboutCropLabel = "ফসল"
    override val aboutAreaLabel = "আয়তন"
    override val aboutStageLabel = "বৃদ্ধির ধাপ"
    override val aboutAreaNotSet = "উল্লেখ নেই"
    override val aboutAppInfoSectionTitle = "অ্যাপ ও লাইসেন্স"
    override val aboutVersionTitle = "অ্যাপ সংস্করণ"
    override val aboutVersionValueFmt = "সংস্করণ %s (%d)"
    override val aboutFontLicensesTitle = "ফন্টের লাইসেন্স"
    override val aboutFontLicensesSubtitle = "Kalpurush ও Google Sans Flex - SIL OFL 1.1"
    override val aboutWeatherCreditTitle = "আবহাওয়ার তথ্য: MET Norway"
    override val aboutWeatherLicenseLink = "CC BY 4.0 লাইসেন্স দেখুন"
    override val aboutWeatherLicenseDesc = "CC BY 4.0 লাইসেন্স ব্রাউজারে খুলুন"
    override val feedTitle = "কৃষি ফিড"
    override val feedOpenDesc = "কৃষি ফিড ও ঝুঁকি সতর্কতা খুলুন"
    override val feedSearchHint = "সংবাদ বা ফসলের তথ্য খুঁজুন…"
    override val feedSearchDesc = "সংবাদ খুঁজুন"
    override val feedSavedFilterDesc = "সংরক্ষিত সংবাদ"
    override val feedSavedEmptyTitle = "কোনো সংরক্ষিত সংবাদ নেই"
    override val feedSavedEmptySubtitle = "যেকোনো সংবাদে বুকমার্ক চাপলে এখানে জমা থাকবে।"
    override val feedCatForYou = "আপনার জন্য"
    override val feedCatBdAgri = "বাংলাদেশ কৃষি"
    override val feedCatPesticideTech = "বালাইনাশক প্রযুক্তি"
    override val feedCatCropRisks = "ফসলের ঝুঁকি"
    override val feedRiskBannerTitleFmt = "ঝুঁকি সতর্কতা: %s (%s)"
    override val feedRiskBannerDetailFmt = "তাপমাত্রা %d°সে • আর্দ্রতা %d%% • বৃষ্টি %.1f মিমি"
    override val feedRiskFogBlightReason = "কুয়াশা ও নাবী ধসা (ব্লাইট) রোগের উচ্চ ঝুঁকি"
    override val feedRiskRainReasonFmt = "ভারী বৃষ্টির সম্ভাবনা (%.1f মিমি)"
    override val feedRiskHumidityReasonFmt = "উচ্চ আর্দ্রতা (%d%%) - ছত্রাকজনিত রোগের ঝুঁকি"
    override val feedRiskWindReasonFmt = "ঝোড়ো বাতাস (%.1f মি/সে) - স্প্রে করা ঝুঁকিপূর্ণ"
    override val feedRiskNotifEnabledChip = "সব সতর্কতা চালু"
    override val feedRiskEnableNotifBtn = "সতর্কতা চালু করুন"
    override val feedReadFullArticleBtn = "সম্পূর্ণ প্রতিবেদন পড়ুন"
    override val feedShareBtn = "শেয়ার"
    override val feedBookmarkBtn = "সংরক্ষণ"
    override val feedBookmarkedBtn = "সংরক্ষিত"
    override val feedLikeDesc = "পছন্দ করুন"
    override val feedUnlikeDesc = "পছন্দ সরান"
    override val feedMoreDesc = "আরও বিকল্প"
    override val feedOfflineBanner = "অফলাইনে সংরক্ষিত সর্বশেষ সংবাদ দেখানো হচ্ছে"
    override val feedLoadErrorMessage = "এখন লাইভ কৃষি সংবাদ লোড করা যায়নি। ইন্টারনেট সংযোগ যাচাই করে আবার চেষ্টা করুন।"
    override val feedEmptyTitle = "কোনো সংবাদ পাওয়া যায়নি"
    override val feedEmptySubtitle = "অন্য বিভাগ বাছাই করুন অথবা রিফ্রেশ করুন।"
    override val feedRetryBtn = "আবার চেষ্টা করুন"
    override val feedJustNow = "এইমাত্র"
    override val feedMinutesAgoFmt = "%s মি. আগে"
    override val feedHoursAgoFmt = "%s ঘ. আগে"
    override val feedDaysAgoFmt = "%s দিন আগে"
    override val feedNotifUnifiedHint = "রিমাইন্ডার, আবহাওয়া ঝুঁকি ও ফিড সতর্কতা একসাথে চালু থাকে।"
}

private object EnglishUiStrings : UiStrings {
    override val appTitle = "সুস্থ ফসল"
    override val appSubtitle = "Smart Crop Care"
    override val languagePillBn = "বাংলা"
    override val languagePillEn = "EN"
    override val authHeadline = "Check crop health in seconds"
    override val authSubhead = "Snap any crop, fruit, or flower for instant care steps."
    override val authFeature1 = "Auto-identify any plant or crop (online)"
    override val authFeature2 = "Offline triage & 28+ disease guides"
    override val authFeature3 = "Voice input & auto offline sync"
    override val signInWithGoogle = "Continue with Google"
    override val signingIn = "Signing in..."
    override val signOut = "Sign out"
    override val signOutConfirmTitle = "Sign out?"
    override val signOutConfirmBody = "Sign in with Google again to access saved data."
    override val authSessionExpiredTitle = "Session expired"
    override val authSessionExpiredDesc = "Please sign in with Google again to continue. Your photo and notes will stay saved."
    override val authReauthenticateBtn = "Sign in again"
    override val authReauthSuccessMsg = "Session refreshed. You can try again now."
    override val cancel = "Cancel"
    override val confirm = "Sign out"
    override val navHome = "Home"
    override val navScan = "Scan"
    override val navHistory = "History"
    override val navFarmsAndGuide = "Farms & Guide"
    override val navFarmsTab = "Farms"
    override val networkOnlineBadge = "Online"
    override val networkOfflineBadge = "Offline"
    override val statusBarOfflineMsg = "Offline - quick check active; syncs online."
    override val pendingSyncBannerTitle = "%d scan(s) queued"
    override val pendingSyncBannerSub = "Auto-analyzes when back online."
    override val pendingSyncInProgress = "Syncing scans..."
    override val pendingSyncNowButton = "Sync Now"
    override val pendingSyncSuccessMsg = "Synced %d scan(s) to History."
    override val homeGreeting = "Welcome,"
    override val homeFarmerFallback = "Farmer"
    override val homeHeroTitle = "Scan any plant or crop"
    override val homeHeroSubtitle = "Auto-identify online or run offline guides."
    override val homeScanCta = "Scan Crop or Plant"
    override val homeQuickCropsTitle = "Quick Crops"
    override val homeStatsScans = "Scans"
    override val homeStatsFarms = "Farms"
    override val homeStatsHealthy = "Healthy"
    override val homeRecentTitle = "Recent Scans"
    override val homeSeeAll = "See all"
    override val homeNoRecentTitle = "No scans yet"
    override val homeNoRecentDesc = "Tap Scan above to start."
    override val cropAuto = "Auto (AI Lens)"
    override val cropRice = "Rice"
    override val cropWheat = "Wheat"
    override val cropPotato = "Potato"
    override val cropChili = "Chili"
    override val cropVegetables = "Vegetables"
    override val cropJute = "Jute & Mustard"
    override val cropMango = "Mango & Litchi"
    override val cropBanana = "Banana & Papaya"
    override val cropFlower = "Flowers"
    override val cropOther = "Other Crops"
    override val cropTipAuto = "Snap any crop, fruit, or flower clearly."
    override val cropTipRice = "Capture the affected rice leaf or panicle in daylight."
    override val cropTipWheat = "Frame the wheat spike or spotted leaf clearly."
    override val cropTipPotato = "Show both upper and lower leaf surfaces."
    override val cropTipChili = "Capture curled leaves or sunken pod spots clearly."
    override val cropTipVegetables = "Focus on spots, mildew, or wilting clearly."
    override val cropTipJute = "Frame dark stem streaks or mustard leaf spots."
    override val cropTipMango = "Show young mango leaves, panicles, or fruit spots."
    override val cropTipBanana = "Capture leaf streaks or spots in natural light."
    override val cropTipFlower = "Frame flower petals, buds, and leaves clearly."
    override val cropTipOther = "Center the affected leaf or stem in daylight."
    override val scanHeaderTitle = "Plant Scan"
    override val scanModeAutoLens = "Auto (AI)"
    override val scanModeSelectCrop = "Select Crop"
    override val scanAutoLensCardTitle = "Auto Plant ID (Online)"
    override val scanAutoLensCardDesc = "Add any photo - AI detects species and disease automatically."
    override val scanAutoLensOfflineTitle = "Auto ID needs internet"
    override val scanAutoLensOfflineDesc = "Queue photo for sync or switch to Select Crop."
    override val scanAutoLensSwitchManualBtn = "Select Crop"
    override val scanAutoAnalyzeButton = "Auto-Identify & Diagnose"
    override val scanStep1Crop = "1. Crop"
    override val scanVarietyLabel = "Variety (Optional)"
    override val scanVarietyAutoDetect = "Auto-detect"
    override val scanExtraInfoToggle = "Add details (type or speak)"
    override val scanCustomVarietyLabel = "Specific variety (e.g., BRRI-28)"
    override val scanCustomVarietyHint = "Leave blank for auto-detect"
    override val scanFarmerNotesLabel = "Extra notes (Optional)"
    override val scanFarmerNotesHint = "Tap mic or type..."
    override val scanStep2Farm = "2. Farm (Optional)"
    override val scanNoFarmSelected = "None"
    override val scanStep3Photo = "3. Photo"
    override val scanTakePhoto = "Camera"
    override val scanPickGallery = "Gallery"
    override val scanChangePhoto = "Change"
    override val scanAnalyzeButton = "Diagnose & Identify"
    override val scanAnalyzeOfflineButton = "Run Offline Check"
    override val scanOfflineNotice = "Offline - runs quick check & queues for sync."
    override val scanAnalyzingTitle = "Analyzing..."
    override val scanAnalyzingSubtitle = "Identifying species and care steps..."
    override val scanPhotoPlaceholder = "Add a clear daylight photo"
    override val scanRetry = "Try Again"
    override val scanSavedBadge = "Saved to History"
    override val scanNewScan = "Scan Another"
    override val scanPhotoPromptTitle = "Snap or pick a leaf photo"
    override val scanOptionalDetailsTitle = "Optional details"
    override val scanOptionalDetailsEmpty = "Farm, variety, or notes"
    override val scanOptionalFarmLabel = "Farm"
    override val scanCropLabel = "Crop"
    override val voiceInputContentDesc = "Voice input"
    override val voiceDialogPrompt = "Speak in Bangla or English..."
    override val voiceOfflineFallbackTip = "Tap your keyboard mic or type here."
    override val offlineTriageTitle = "Offline Check"
    override val offlineRoughCheckBadge = "Rough check (offline)"
    override val offlineExpandSignalsLabel = "View leaf color signals"
    override val offlineTriageSubtitle = "On-device leaf color analysis"
    override val offlineQueuedBadge = "Queued for AI sync when online"
    override val offlineHealthyLikelyBadge = "Leaf color looks mostly healthy green"
    override val offlineAutoSwitchHint = "Auto ID runs once online. Switch to Select Crop for offline guides."
    override val offlineMetricsTitle = "Leaf Telemetry"
    override val offlineMetricGreen = "Healthy"
    override val offlineMetricYellow = "Yellow"
    override val offlineMetricDark = "Spots"
    override val offlineMetricWhite = "Mold"
    override val offlineLowLightHint = "Dim photo - daylight improves accuracy."
    override val offlineSymptomFilterLabel = "Refine by symptom"
    override val symptomDarkSpots = "Dark Spots"
    override val symptomYellowing = "Yellowing"
    override val symptomWhiteMold = "White Mold"
    override val symptomLeafCurl = "Leaf Curl"
    override val offlineMatchedGuidesTitle = "Matched Crop Guides"
    override val offlineWillAutoSyncNote = "Auto-analyzes and saves to History once online."
    override val offlineConfidenceFmt = "Confidence: %d%%"
    override val offlineMetricCurl = "Curl"
    override val offlineMetricWilting = "Wilt"
    override val offlinePrimaryMatchTitle = "Primary Assessment"
    override val offlineAlternativeMatchesTitle = "Other Matches"
    override val offlineImmediateActionsLabel = "Immediate Actions"
    override val offlinePossibleCauseLabel = "Possible Cause"
    override val offlineAlsoPossibleFmt = "Also possible: %s"
    override val offlineLowConfidenceBanner = "Low confidence - answer quick questions below"
    override val offlineQuestionnaireTitle = "Quick Questions"
    override val offlineQuestionnaireSubtitle = "Answers narrow down the top match."
    override val offlineQuestionYellowing = "Are leaves turning yellow?"
    override val offlineQuestionDarkSpots = "Are there dark or brown spots?"
    override val offlineQuestionLeafCurl = "Are young leaves curling?"
    override val offlineQuestionWhiteCoating = "Is there a white powdery layer?"
    override val offlineQuestionWilting = "Are leaves or stems wilting?"
    override val offlineAnswerYes = "Yes"
    override val offlineAnswerNo = "No"
    override val offlineAnswerUnsure = "Unsure"
    override val offlineSetReminderBtn = "Set Care Reminder"
    override val offlineAutoDetectedCropFmt = "Estimate: %s"
    override val offlineDetectedCropApplyBtn = "Open Guide"
    override val resultPlantOverviewTitle = "Plant Info"
    override val resultConfidence = "Confidence"
    override val resultStatusHealthy = "Healthy"
    override val resultStatusMild = "Mild"
    override val resultStatusSevere = "Urgent"
    override val resultSymptomsTitle = "Symptoms"
    override val resultActionsTitle = "Immediate Actions"
    override val resultPreventionTitle = "Prevention"
    override val resultAgronomistTitle = "Agronomist Advice"
    override val resultAgronomistDefault = "Consult your local agriculture office if symptoms spread."
    override val resultDisclaimer = "Advisory only - verify chemical treatments with a local specialist."
    override val resultLowTrustHeaderTitle = "Unclear result - retake photo needed"
    override val resultSafetyLine = "Read the label, wear protection, keep away from children and water sources, and observe the pre-harvest interval."
    override val resultMoreDetailsToggle = "More details (symptoms, prevention & plant info)"
    override val resultSevereConsultOfficer = "Severe symptoms detected - do not use unverified sprays. Consult your nearest Krishi/DAE officer."
    override val resultAskFollowUpTitle = "Ask Follow-Up"
    override val resultAskPlaceholder = "e.g., Organic treatment?"
    override val resultSendQuestion = "Ask"
    override val resultQuickQ1 = "Organic treatment?"
    override val resultQuickQ2 = "Stop spread?"
    override val historyTitle = "Scan History"
    override val historySearchHint = "Search crop or disease..."
    override val historyCountFmt = "%d scans"
    override val historyFilterAll = "All"
    override val historyFilterReminders = "Reminders"
    override val historyActiveReminderBadgeFmt = "Reminder: %s"
    override val historyEmptyTitle = "No scans yet"
    override val historyEmptySubtitle = "Saved plant scans appear here."
    override val historyFilterEmptyTitle = "No matching scans"
    override val historyFilterEmptySubtitle = "Try a different filter or clear your search."
    override val historyClearFiltersBtn = "Show All"
    override val historySelectPromptTitle = "Select a scan"
    override val historySelectPromptSubtitle = "Pick a scan from the list to inspect diagnosis and care steps."
    override val historyStartScanBtn = "Start First Scan"
    override val historyDeleteConfirmTitle = "Delete scan?"
    override val historyDeleteConfirmBody = "This record will be permanently removed."
    override val delete = "Delete"
    override val close = "Close"
    override val tabMyFarms = "My Farms"
    override val tabDiseaseGuide = "Disease Guide"
    override val farmAddButton = "Add Farm"
    override val farmEmptyTitle = "No farms yet"
    override val farmEmptySubtitle = "Add plots to organize scans by location."
    override val farmDialogAddTitle = "Add Farm"
    override val farmDialogEditTitle = "Edit Farm"
    override val farmNameLabel = "Farm Name"
    override val farmNameHint = "e.g., North Rice Plot"
    override val farmLocationLabel = "Location / Upazila"
    override val farmLocationHint = "e.g., Bogura Sadar"
    override val farmCropLabel = "Primary Crop"
    override val farmPlotsLabel = "Plots"
    override val farmNotesLabel = "Notes (Optional)"
    override val farmSaveButton = "Save"
    override val farmPlotsUnit = "plots"
    override val farmNameRequiredError = "Enter a farm name."
    override val farmCountFmt = "%d farms"
    override val farmScanCountFmt = "%d scans"
    override val farmNoScansYet = "No scans yet"
    override val farmDeleteConfirmTitle = "Delete farm?"
    override val farmDeleteConfirmBodyFmt = "Remove %s from your farms? Past scans remain in History."
    override val farmsSupportingPaneTitle = "Recovery & Nearby"
    override val guideSubtitle = "28+ crop & garden diseases (offline)"
    override val guideSearchPlaceholder = "Search crop or disease..."
    override val guideFilterAllCrops = "All"
    override val guideNoMatches = "No matching diseases found."
    override val guideCountFmt = "%d guides"
    override val guideClearFiltersBtn = "Show All"
    override val guideMoreDetailsLabel = "Cause, prevention & nearby help"
    override val guideSymptomsLabel = "Symptoms"
    override val guideControlLabel = "Control"
    override val scanPhotoSavedServerBadge = "Saved online"
    override val notificationChannelName = "Offline Scan Sync Alerts"
    override val notificationChannelDesc = "Notifies when queued offline scans finish AI analysis."
    override val notificationSingleTitle = "Analysis Ready • %s"
    override val notificationMultiTitle = "%d Results Ready"
    override val notificationTapToView = "Tap to view diagnosis & nearby shops."
    override val enableSyncAlertsButton = "Enable Alerts"
    override val syncAlertsActiveBadge = "Sync alerts active"
    override val locationStepTitle = "Nearby Shops & Offices (GPS)"
    override val locationActiveLabel = "Location active"
    override val locationPermissionPrompt = "Allow location for nearby shops and agriculture offices."
    override val locationPermissionEnableBtn = "Enable Location"
    override val locationPermissionFallbackHint = "Farm location will be used instead."
    override val nearbyCardTitle = "Nearby Solutions & Shops"
    override val nearbyLocationAreaLabel = "Area"
    override val nearbyAdvisoryLabel = "Where to Get Care"
    override val nearbyAgroSupplyTitle = "Nearby Agro Shops & Offices"
    override val nearbyAgroNoneMapped = "No shops mapped nearby - search in Google Maps below."
    override val nearbyFindAgroMapsBtn = "Agro Shops (Maps)"
    override val nearbyFindDaeMapsBtn = "Ag Office (Maps)"
    override val nearbyDefaultAdvisoryFallback = "Consult a licensed local agro dealer or Upazila Agriculture Office (DAE)."
    override val nearbyBangladeshAreaFallback = "Current area"
    override val openInMapsLabel = "Maps"
    override val guidePossibleCauseTitle = "Possible Cause"
    override val guidePreventionTitle = "Prevention"
    override val guideScanThisCropBtn = "Scan This Crop"
    override val translatingResultLabel = "Translating..."
    override val actionSetCareReminder = "Reminder"
    override val actionMarkTreated = "Start treatment"
    override val treatmentStartedBadgeFmt = "Treated: %s"
    override val treatmentStartedSuccessMsg = "Treatment started."
    override val beforeAfterTitle = "Before & after comparison"
    override val beforeAfterModeActual = "Actual follow-up"
    override val beforeAfterModeExpected = "Possible (AI)"
    override val recoveryProbabilityLabel = "Recovery"
    override val beforeLabel = "Before"
    override val afterFollowUpLabel = "After"
    override val beforeAfterAddPhotoBtn = "+ Add Photo"
    override val beforeAfterAddAfterHint = "+ Add After Photo"
    override val beforeAfterRemovePhotoBtn = "Remove"
    override val beforeAfterChooseSourceTitle = "Add After Photo"
    override val beforeAfterComparingLabel = "Comparing photos..."
    override val beforeAfterDifferencesTitle = "Observed Changes"
    override val beforeAfterExpectedUnavailableSpark = "AI image preview requires paid plan. Use \"Actual follow-up\" to compare your photo."
    override val beforeAfterOfflineCompareHint = "Photo added. Connect online to compute recovery score."
    override val beforeAfterNoOriginalHint = "Photo added, original missing for comparison."
    override val beforeAfterLoadError = "Failed to load photo. Try again."
    override val beforeAfterPickScanHint = "Pick a scan to see how the crop has recovered."
    override val beforeAfterEmptyHint = "No scans to compare yet. Scan a crop first, then add a follow-up photo here."
    override val beforeAfterEmptyCta = "Scan a crop"
    override val takeFollowUpScanBtn = "Full Follow-Up Scan"
    override val noFollowUpYetDesc = "Add a follow-up photo."
    override val followUpBannerTitle = "Follow-Up Active"
    override val followUpBannerDescFmt = "Comparing: %s"
    override val followUpBannerClear = "Cancel"
    override val tapToViewFollowUpHint = "Details"
    override val reminderDialogTitle = "Care Reminder"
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
    override val reminderCustomDaysLabel = "Days (1-90)"
    override val reminderNoteLabel = "Note (Optional)"
    override val reminderNoteHint = "e.g., Spray fungicide..."
    override val reminderSaveButton = "Save"
    override val reminderFutureError = "Pick a future date and time."
    override val reminderCustomDaysError = "Enter 1 to 90 days."
    override val reminderScheduledMsg = "Reminder saved."
    override val reminderDoneMsg = "Marked done."
    override val reminderSnoozedMsg = "Snoozed for 1 hour."
    override val reminderDeletedMsg = "Reminder removed."
    override val homeRemindersTitle = "Upcoming reminders"
    override val homeRemindersAddBtn = "Add"
    override val homeRemindersEmptyTitle = "No reminders yet"
    override val homeRemindersEmptyDesc = "Set a time for spraying or a follow-up scan."
    override val reminderPickerDialogTitle = "Select Scan"
    override val reminderPickerGeneralCare = "General Plot Care"
    override val reminderPickerGeneralCrop = "Farm Care"
    override val nearbyCachedOfflineTitle = "Saved Agro Shops"
    override val nearbyCachedAtFmt = "Saved: %s"
    override val nearbyCachedEmptyDesc = "Scan online once to save nearby agro shops offline."
    override val reminderSnoozedBadge = "Snoozed"
    override val reminderDueNowBadge = "Due now"
    override val reminderActionDone = "Done"
    override val reminderActionSnooze = "Snooze 1h"
    override val reminderExactAlarmPrompt = "Allow exact alarms for on-time alerts."
    override val reminderExactAlarmEnableBtn = "Allow"
    override val reminderNotifChannelName = "Care Reminders"
    override val reminderNotifChannelDesc = "Alerts you at scheduled crop spray and checkup times."
    override val reminderNotifTitleFmt = "Care Time • %s"
    override val reminderNotifDefaultBodyFmt = "%s - Scheduled care or checkup due."
    override val topBarMoreOptionsDesc = "More options"
    override val menuNearbyShops = "Nearby shops & Krishi offices"
    override val menuReminders = "Reminders"
    override val menuThemeAndColors = "Theme & colour"
    override val themeCustomizeContentDesc = "Theme & colour"
    override val themeDialogTitle = "Theme & colour"
    override val themeDialogSubtitle = "Choose light or dark mode, text size, and colours"
    override val themeBackDesc = "Back"
    override val themeFollowSystemTitle = "Follow system"
    override val themeFollowSystemDesc = "Match your phone's light or dark mode"
    override val themeBrightnessLabel = "Theme mode"
    override val themeBrightnessModeSubtitle = "Choose Light, Dark, or time-based Auto"
    override val themeBrightnessSystem = "Auto"
    override val themeBrightnessAuto = "Auto"
    override val themeBrightnessAutoHint = "Dark from 6:00 PM to 6:00 AM, light otherwise"
    override val themeBrightnessLight = "Light"
    override val themeBrightnessDark = "Dark"
    override val themeColorPaletteLabel = "Colour palette"
    override val themePresetBotanical = "Botanical"
    override val themePresetOcean = "Ocean"
    override val themePresetAmber = "Amber"
    override val themePresetBerry = "Berry"
    override val themePresetViolet = "Violet"
    override val themePresetSlate = "Slate"
    override val themePresetRed = "Red"
    override val themePresetGreen = "Green"
    override val themePresetTeal = "Teal"
    override val themePresetIndigo = "Indigo"
    override val themePresetPink = "Pink"
    override val themePresetYellow = "Yellow"
    override val themeMoreColorsTitle = "More colour options"
    override val themeMoreColorsDesc = "Extra colours, custom picker, wallpaper & photo"
    override val themeAdditionalColorsLabel = "More seed colours"
    override val themeCustomColorLabel = "Custom colour"
    override val themeCustomHueLabel = "Hue"
    override val themeCustomHexLabel = "Hex colour"
    override val themeCustomHexApplyBtn = "Apply"
    override val themeCustomHexError = "Enter a 6-digit hex code like #1F6FB2"
    override val themePreviewTitle = "Live preview"
    override val themePreviewSubtitle = "Healthy, mild & severe badge colours stay fixed"
    override val themeWallpaperApiUnavailable = "Wallpaper colours require Android 8.1 or newer."
    override val themeModeSageTitle = "Botanical (Default)"
    override val themeModeSageDesc = "Original light botanical sage palette"
    override val themeModeSystemWallpaperTitle = "From wallpaper"
    override val themeModeSystemWallpaperDesc = "Follows your phone's wallpaper and updates when you change it."
    override val themeModeSystemWallpaperEmpty = "This phone doesn't share wallpaper colors with apps. Pick a photo instead."
    override val themePickWallpaperBtn = "From a photo"
    override val themePickPhotoTitle = "From a photo"
    override val themePickPhotoDesc = "Choose any picture from your gallery."
    override val themeExtractedSwatchesLabel = "Extracted photo color"
    override val themeDoneBtn = "Done"
    override val reminderBarNoReminder = "No reminder set"
    override val reminderBarNextFmt = "Next: %s"
    override val reminderBarSetOrEdit = "Set / Edit"
    override val reminderSetterHeader = "Set Care Reminder"
    override val reminderSetterEditHeader = "Edit Care Reminder"
    override val reminderDateToday = "Today"
    override val reminderDateTomorrow = "Tomorrow"
    override val reminderDatePick = "Pick date"
    override val reminderPreviousLabel = "Previous reminders"
    override val reminderHubTitle = "Reminder Hub"
    override val reminderHubIconDesc = "Open Reminder Hub"
    override val reminderHubFilterUpcoming = "Upcoming"
    override val reminderHubFilterCompleted = "Completed"
    override val reminderHubFilterAll = "All"
    override val reminderHubEmptyCompleted = "No completed reminders yet"
    override val reminderHubTapEditHint = "Tap to edit • Swipe right done • Swipe left delete"
    override val reminderHubViewScanBtn = "View Scan"
    override val reminderHubEditBtn = "Edit"
    override val reminderCompletedBadge = "Completed"
    override val reminderUpdatedMsg = "Reminder updated."
    override val nearbyScreenTitle = "Nearby Agro Services"
    override val nearbyTopBarContentDesc = "Nearby shops & map"
    override val nearbyHomeCardTitle = "Nearby Agro Shops & Offices"
    override val nearbyHomeCardSubtitle = "Find pesticide, seed stores, markets & agriculture offices"
    override val nearbyHomeCardCta = "View Map & List"
    override val nearbyViewAllMapBtn = "View all on Map"
    override val nearbyViewMapTab = "Map"
    override val nearbyViewListTab = "List"
    override val nearbyRefreshContentDesc = "Refresh nearby places"
    override val nearbyFilterAll = "All"
    override val nearbyFilterPesticide = "Pesticide"
    override val nearbyFilterSeed = "Seed"
    override val nearbyFilterKrishiOffice = "Krishi Office"
    override val nearbyFilterMarket = "Market"
    override val nearbyDistanceRadiusLabel = "Radius:"
    override val nearbyDistanceKmFmt = "%d km"
    override val nearbyOpenGoogleMapsBtn = "Open in Google Maps"
    override val nearbyNavigateBtn = "Navigate"
    override val nearbyCallBtn = "Call"
    override val nearbyAddressLabel = "Address"
    override val nearbyPhoneLabel = "Phone"
    override val nearbyApproxLocationBanner = "Location accuracy is currently low - move outdoors or tap Refresh."
    override val nearbyGpsOffBanner = "Device GPS / Location is turned off. Turn it on for accurate results."
    override val nearbyTurnOnGpsBtn = "Turn on GPS"
    override val nearbyApproxPermissionBanner = "Precise location is off in app permissions - allow Precise location."
    override val nearbyAllowPreciseBtn = "Allow Precise"
    override val nearbyWeakGpsSignalBanner = "GPS signal is weak indoors - move to an open spot or tap Refresh."
    override val nearbyRefreshGpsBtn = "Refresh"
    override val nearbyPermissionRequiredTitle = "Location access finds nearby agro shops"
    override val nearbyPermissionRequiredDesc = "Allow location to locate nearby pesticide stores, seed shops, and Krishi offices."
    override val nearbyAllowLocationBtn = "Allow Location"
    override val nearbyEmptyFilterTitle = "No places found in this range"
    override val nearbyEmptyFilterDesc = "Try increasing the distance radius or search directly in Google Maps."
    override val nearbyOfflineCacheNotice = "Showing cached offline nearby places."
    override val nearbyYouAreHere = "Your location"
    override val nearbyPlacesCountFmt = "%d places"
    override val nearbyZoomInDesc = "Zoom in map"
    override val nearbyZoomOutDesc = "Zoom out map"
    override val nearbyRecenterDesc = "Center on my location"
    override val nearbyViewOnMapsBtn = "View on Maps"
    override val nearbyLiveMapBadge = "Interactive Map"
    override val nearbyOsmAttributionLabel = "© OpenStreetMap contributors"
    override val nearbyOsmAttributionContentDesc = "View OpenStreetMap copyright and contributors"
    override val nearbyOsmReportIssueLabel = "Report a map issue"
    override val nearbyResetFiltersBtn = "Show All (15 km)"
    override val nearbyExpandedListTitle = "Nearby Places"
    override val nearbyTilesUnavailableNotice = "Map tiles unavailable - offline vector grid & pins active"
    override val nearbyFallbackDirectoryBanner = "Find your upazila agriculture office at dae.gov.bd"
    override val nearbyFallbackBadge = "Offline Reference (Verify DAE)"
    override val trustLevelHighLabel = "High confidence"
    override val trustLevelMediumLabel = "Possible match"
    override val trustLevelLowLabel = "Low certainty - verify"
    override val trustLevelRetakeLabel = "Retake photo needed"
    override val trustLevelPreliminaryLabel = "Preliminary (offline)"
    override val retakeCardTitle = "Photo unclear - please retake"
    override val retakeCardActionBtn = "Retake Photo"
    override val imageIssueBlurryTip = "Photo is blurry. Hold steady and focus closely on the affected leaf or fruit."
    override val imageIssueTooDarkTip = "Photo is too dark. Take a picture in bright daylight for a reliable check."
    override val imageIssueTooFarTip = "Subject is too far away. Move closer so the affected leaf fills the frame."
    override val imageIssueNotPlantTip = "No crop or leaf detected clearly. Please capture a photo of your plant."
    override val imageIssueGlareTip = "Strong glare on the leaf. Shade the leaf gently and retake the photo."
    override val candidateDiseasesTitle = "Other possibilities"
    override val candidateDiseasesLowTrustTitle = "Possible matches (low confidence)"
    override val candidateDiseasesSubtitle = "Compare these close alternatives before treating:"
    override val recommendedProductsTitle = "Approved Input Guide"
    override val recommendedProductsActiveIngredientLabel = "Active ingredient:"
    override val recommendedProductsDoseLabel = "Dose:"
    override val recommendedProductsWaitingPeriodLabel = "Harvest waiting period:"
    override val recommendedProductsGearLabel = "Protective gear:"
    override val recommendedProductsMaxAppsFmt = "Max applications: %d"
    override val recommendedProductsReapplyFmt = "Reapply interval: %d days"
    override val recommendedProductsSourceLabel = "Source:"
    override val recommendedProductsVerifyBadge = "Verify with Ag Office"
    override val recommendedProductsDisclaimer = "Verify exact product name, dose, and harvest waiting interval with your Upazila Agriculture Office before spraying."
    override val themeTextSizeLabel = "Text size"
    override val themeTextSizeNormal = "Normal"
    override val themeTextSizeLarge = "Large"
    override val themeTextSizeExtraLarge = "Extra large"
    override val homeTodayTitle = "Today"
    override val homeTodayDueFmt = "%d due today"
    override val homeTodayActiveTreatmentFmt = "%d active treatment"
    override val homeTodayClearDesc = "All caught up. Check leaves weekly for early signs."
    override val homeTodayFirstScanAction = "Take first scan"
    override val homeTodayReviewRemindersAction = "Review due tasks"
    override val homeTodayAddFarmAction = "Add a farm"
    override val homeWeatherRiskCheckLabel = "Weather risk"
    override val homeWeatherRiskTodoStatus = "Check live"
    override val homeWeatherRiskDisabledStatus = "Off"
    override val homeAddFirstFarmTitle = "Add your first farm"
    override val homeAddFirstFarmDesc = "Track your fields, primary crops, and recent health status together."
    override val homeAddFirstFarmBtn = "Add farm"
    override val homeFarmHealthTitle = "Farm health"
    override val homeFarmCountFmt = "%d farms"
    override val homeHealthyCountFmt = "%d healthy"
    override val homeAttentionCountFmt = "%d need care"
    override val homeManageFarmsBtn = "Manage"
    override val homeRemindersGroupToday = "Today"
    override val homeRemindersGroupTomorrow = "Tomorrow"
    override val homeRemindersGroupLater = "Later"
    override val homeRemindersCompactEmpty = "Set spray or follow-up reminders"
    override val actionShareDiagnosis = "Share"
    override val shareDiagnosisChooserTitle = "Share Diagnosis Report"
    override val shareReportHeader = "সুস্থ ফসল - Crop Diagnosis Report"
    override val shareReportCropLabel = "Crop"
    override val shareReportDiseaseLabel = "Assessment"
    override val shareReportStatusLabel = "Status"
    override val shareReportConfidenceLabel = "Confidence"
    override val shareReportSummaryLabel = "Summary"
    override val shareReportActionsLabel = "Immediate Actions"
    override val shareReportProductsLabel = "Verified Input Notes"
    override val shareReportSafetyFooter = "Safety Notice: Advisory only - verify exact product name, dose, and pre-harvest interval (PHI) with your Upazila Agriculture Office before spraying."
    override val shareOfflinePreliminaryNote = "Preliminary offline check - full AI analysis will sync when online."
    override val feedbackCardTitle = "Was this diagnosis helpful?"
    override val feedbackYesBtn = "Yes, helpful"
    override val feedbackNoBtn = "No, not helpful"
    override val feedbackReasonPrompt = "What missed the mark? (Optional)"
    override val feedbackReasonWrongCrop = "Wrong crop"
    override val feedbackReasonWrongDisease = "Wrong disease"
    override val feedbackReasonUnclearSteps = "Unclear steps"
    override val feedbackThanksTitle = "Thanks for your feedback!"
    override val feedbackThanksPositiveDesc = "Your feedback helps improve crop guidance."
    override val feedbackThanksNegativeDesc = "Consider retaking a closer leaf photo in daylight or consulting your Upazila DAE officer."
    override val weatherRiskDialogDesc = "Live temperature, humidity, wind, and 3-day rain outlook help estimate leaf fungal risk and safe spray windows for your area."
    override val weatherRiskStatusOn = "Live crop weather advisories active"
    override val weatherRiskStatusOff = "Weather alerts are currently turned off"
    override val loading = "Loading..."
    override val errorGeneric = "Something went wrong. Please try again."
    override val cameraUnavailable = "Camera unavailable. Pick from Gallery."
    override val scanBlurWarningTitle = "Photo looks slightly blurry"
    override val scanBlurWarningDesc = "For best accuracy, steady your phone and capture a sharper close-up - or analyze this photo anyway."
    override val scanCheckingPlantLabel = "Checking if this is a plant..."
    override val scanPlantDetectedBadge = "Plant detected"
    override val scanNotPlantTitle = "Not a plant photo"
    override val scanNotPlantTitleDetectedFmt = "Not a plant photo (%s detected)"
    override val scanNotPlantDescGeneric = "Please capture or select a clear photo of a plant."
    override val scanNotPlantDescDetectedFmt = "Please capture or select a clear photo of a plant."
    override val scanNotPlantDismissBtn = "Dismiss"
    override val scanNotPlantTryAgainBtn = "Try Again"
    override val scanDailyCapWarningTitleFmt = "Daily scan advisory (%d/%d today)"
    override val scanDailyCapWarningDesc = "You've reached today's recommended AI scan pace. Urgent checks still work anytime, or review saved results in History."
    override val actionReadAloud = "Read aloud"
    override val actionStopReading = "Stop"
    override val resultWhatToDoNowTitle = "What to do now"
    override val resultCauseTitle = "Cause"
    override val resultAskAgronomistBtn = "Ask the agronomist"
    override val scanStageCheckingQuality = "Checking photo quality..."
    override val scanStageCheckingSpots = "Checking leaf spots..."
    override val scanStageBuildingPlan = "Building treatment plan..."
    override val scanAnalyzingLeaveHint = "You can leave this screen - we'll notify you when it's ready."
    override val historyGroupThisWeek = "This week"
    override val historyGroupEarlier = "Earlier"
    override val retryButton = "Retry"
    override val farmOpenPlansFmt = "%d open plans"
    override val farmRiskLow = "Low risk"
    override val farmRiskMedium = "Medium risk"
    override val farmRiskHigh = "High risk"
    override val recoveryTimelineTitle = "Recovery timeline"
    override val nearbyBottomSheetPlacesTitle = "Nearby places"
    override val onboardingSkipBtn = "Skip"
    override val onboardingNextBtn = "Next"
    override val onboardingFinishBtn = "Get started"
    override val onboardingLangTitle = "Choose your language"
    override val onboardingLangDesc = "You can switch languages anytime from the top menu."
    override val onboardingPrefsTitle = "Your crops & area"
    override val onboardingPrefsDesc = "Pick your main crops and enter your district or upazila for local context."
    override val onboardingDistrictLabel = "District / Upazila"
    override val onboardingDistrictHint = "e.g. Bogura Sadar"
    override val onboardingCropsLabel = "Select main crops (optional)"
    override val onboardingFarmTitle = "Add your first farm (optional)"
    override val onboardingFarmDesc = "Track scans, treatments, and risks in one place, or skip and add later."
    override val permCameraTitle = "Camera access needed"
    override val permCameraDesc = "Camera access lets you capture clear close-ups of leaves for accurate crop checks."
    override val permLocationTitle = "Location access needed"
    override val permLocationDesc = "Location helps find nearby agro shops and your Upazila Agriculture Office."
    override val permNotifTitle = "Turn on notifications"
    override val permNotifDesc = "Allow notifications once to automatically enable care reminders, crop and weather risk alerts in Agri Feed, and scan updates together."
    override val permAllowBtn = "Continue"
    override val permNotNowBtn = "Not now"
    override val notificationBackgroundScanTitleFmt = "%s check ready"
    override val notificationBackgroundScanBody = "Tap to view your diagnosis and next steps."
    override val weatherLoadingLabel = "Loading weather..."
    override val weatherUnavailableShort = "Tap to refresh"
    override val weatherRiskLevelLow = "Low risk"
    override val weatherRiskLevelModerate = "Moderate risk"
    override val weatherRiskLevelHigh = "High risk"
    override val weatherSpraySuitableLabel = "Good window for spraying"
    override val weatherSprayAvoidLabel = "Avoid spraying now"
    override val weatherHumidityShortFmt = "%d%% RH"
    override val weatherWindLabel = "Wind"
    override val weatherRainChanceLabel = "Rain chance"
    override val weatherRainAmountLabel = "Rainfall"
    override val weatherRainMmFmt = "%.1f mm"
    override val weatherWindMsFmt = "%.1f m/s"
    override val weatherFeelsLikeFmt = "Feels like %d°C"
    override val weatherForecast3DayTitle = "3-Day Forecast"
    override val weatherRefreshBtn = "Refresh"
    override val weatherOfflineCacheHint = "Showing last saved forecast (offline)"
    override val weatherFetchFailedHint = "Couldn't load live weather right now. Check internet and tap Refresh."
    override val weatherCondClear = "Clear sky"
    override val weatherCondPartlyCloudy = "Partly cloudy"
    override val weatherCondCloudy = "Cloudy"
    override val weatherCondFog = "Foggy"
    override val weatherCondDrizzle = "Light drizzle"
    override val weatherCondRain = "Rainy"
    override val weatherCondHeavyRain = "Heavy rain"
    override val weatherCondSnow = "Snow / sleet"
    override val weatherCondStorm = "Thunderstorm"
    override val weatherAdviceHighRisk = "High humidity or rain risk - elevated blight & fungal spread; avoid spraying before rain."
    override val weatherAdviceModerateRisk = "Moderate humidity or breeze - apply any foliar spray in calm morning or late afternoon hours."
    override val weatherAdviceLowRisk = "Favorable dry conditions - good window for routine crop inspection or spraying."
    override val weatherChipLiveFmt = "%d°C • %s"
    override val weatherTodayLabel = "Today"
    override val weatherTomorrowLabel = "Tomorrow"
    override val loadMoreScansBtn = "Load more"
    override val menuAccountAndData = "Account & data"
    override val accountDeleteDialogTitle = "Delete account & all data"
    override val accountDeleteDialogSummary = "This permanently deletes your cloud profile and all stored app data tied to this account. This action cannot be undone."
    override val accountDeleteDataList = "• Google account link (name, email, user ID)\n• All saved farms and plots\n• All crop scan history & photos\n• Care reminders, treatment plans & feedback\n• Local offline cache, pending scans & user preferences"
    override val accountDeleteKeepLanguageNote = "Note: Your app language preference (বাংলা / English) is kept on this device."
    override val accountDeleteCheckboxLabel = "I understand my account and all data will be permanently deleted"
    override val accountDeleteConfirmBtn = "Delete permanently"
    override val accountDeleteOfflineError = "An active internet connection is required to delete your account and cloud data."
    override val accountDeleteStepReauth = "Re-authenticating your Google account..."
    override val accountDeleteStepCloud = "Deleting cloud farms, scan photos, reminders & history..."
    override val accountDeleteStepLocal = "Clearing device cache, alarms & queued scans..."
    override val accountDeleteStepAuth = "Finishing account removal..."
    override val accountDeleteFailedHint = "Could not complete deletion. Check your internet connection and Google sign-in, then retry."
    override val growthStageSeedling = "Seedling"
    override val growthStageVegetative = "Vegetative"
    override val growthStageFlowering = "Flowering"
    override val growthStageFruiting = "Fruiting / Grain Fill"
    override val growthStageMature = "Mature / Pre-harvest"
    override val growthStageUnknown = "Not specified"
    override val planStatusActive = "Active"
    override val planStatusImproving = "Improving"
    override val planStatusSame = "Same"
    override val planStatusWorse = "Worse"
    override val planStatusCompleted = "Completed"
    override val treatmentPlanCardTitle = "Treatment Plan"
    override val treatmentPlanFollowUpDaysLabel = "Follow-up days:"
    override val treatmentPlanDayFmt = "Day %d"
    override val treatmentPlanEditDaysBtn = "Edit days"
    override val treatmentPlanDayOffsetFmt = "Day %d"
    override val treatmentPlanTakeFollowUpBtn = "Take Follow-up Photo"
    override val treatmentPlanWorseEscalateNotice = "Condition worsened twice in a row - please consult an agriculture officer."
    override val guidedCaptureTitle = "Guided Camera"
    override val guidedCaptureReady = "Good framing - ready to capture"
    override val guidedCaptureMoveCloser = "Move closer to leaf"
    override val guidedCaptureMoreLight = "Need more light"
    override val guidedCaptureHoldSteady = "Hold steady"
    override val guidedCaptureGhostHint = "Align leaf with the 30% ghost overlay from your previous scan"
    override val guidedCaptureUseAnyway = "Use anyway"
    override val guidedCaptureShutterBtn = "Capture"
    override val guidedCaptureFallbackSystemBtn = "Use system camera"
    override val ttsPauseBtn = "Pause"
    override val ttsResumeBtn = "Resume"
    override val ttsSpeedLabel = "Speed"
    override val ttsBanglaMissingTitle = "Bangla Voice Not Installed"
    override val ttsBanglaMissingBody = "Bangla Text-to-Speech voice data is missing on this device. Open system TTS settings to download Bangla (Bangladesh) speech data."
    override val ttsOpenSettingsBtn = "Open TTS Settings"
    override val weatherAlertChannelName = "Farm Weather Risk Alerts"
    override val weatherAlertChannelDesc = "Daily notifications when a farm faces moderate or high weather-driven disease risk."
    override val weatherAlertTitleFmt = "Weather Risk Alert: %s (%s)"
    override val weatherAlertBodyHint = "High humidity or rain may accelerate disease spread. Inspect leaves and time sprays carefully."
    override val weatherRiskHigh = "High Risk"
    override val weatherRiskModerate = "Moderate Risk"
    override val weatherRiskLow = "Low Risk"
    override val weatherAttributionText = "Weather data from MET Norway"
    override val weatherAlertsMuteLabel = "Mute daily alerts"
    override val weatherAlertsMutedBadge = "Muted"
    override val weatherLastUpdatedFmt = "Updated: %s"
    override val escalateSectionTitle = "Expert Support"
    override val escalateCallKrishiCenterBtn = "Call Krishi Call Centre (16123)"
    override val escalateCallUpazilaOfficeFmt = "Call: %s"
    override val escalateServiceHoursNote = "Please check service hours before calling (16123 usually 7 AM-9 PM; Upazila DAE office 9 AM-4 PM)."
    override val feedbackSelectCropLabel = "Select correct crop"
    override val feedbackSelectDiseaseLabel = "Select correct disease"
    override val feedbackNotSureOption = "Not sure"
    override val feedbackPhotoConsentCheckbox = "Allow my photo to improve the app (optional)"
    override val feedbackSubmitBtn = "Submit Feedback"
    override val menuLocalUnits = "Local units & sprayer"
    override val localUnitsDialogTitle = "Local Area & Dose Units"
    override val localUnitsAreaUnitLabel = "Preferred Area Unit"
    override val localUnitsBighaSizeLabel = "1 Bigha in sq meters (default 1337.8)"
    override val localUnitsDoseModeLabel = "Approved Product Dose Display"
    override val localUnitsDosePerLiter = "Per Liter"
    override val localUnitsDosePerTank = "Per Sprayer Tank"
    override val localUnitsTankSizeLabel = "Sprayer Tank Size (Liters)"
    override val localUnitsVerifiedOnlyHint = "Only approved catalog product doses are scaled to sprayer tank size."
    override val timelineTrendBaseline = "Baseline"
    override val timelineTrendImproving = "Improving"
    override val timelineTrendSame = "Same"
    override val timelineTrendWorse = "Worse"
    override val timelineDeltaFmt = "%+d%%"
    override val farmGrowthStageLabel = "Growth Stage"
    override val farmAreaLabel = "Plot Area (Optional)"
    override val farmAreaValueHint = "e.g., 2.5"
    override val farmPlantingDateLabel = "Planting Date"
    override val farmHarvestDateLabel = "Expected Harvest Date"
    override val farmClearDateBtn = "Clear"
    override val farmPreHarvestConflictFmt = "PHI Warning: Harvest is in %d days, but an active treatment requires a %d-day pre-harvest interval!"
    override val resultReadMoreGuideBtn = "Read more in guide"
    override val guideSimilarDiseasesTitle = "Similar diseases"
    override val duplicateScanTitle = "You scanned this recently"
    override val duplicateScanDesc = "A matching photo for this crop was already analyzed within the last 24 hours. Open the saved diagnosis to save data, or scan again."
    override val duplicateScanViewResultBtn = "View previous result"
    override val duplicateScanAnywayBtn = "Scan anyway"
    override val recoveryEstimateLabel = "Estimate"
    override val inAppUpdateAvailableTitle = "A new update is available on Google Play"
    override val inAppUpdateReadyTitle = "Update downloaded - restart to apply"
    override val inAppUpdateActionBtn = "Update"
    override val inAppUpdateRestartBtn = "Restart"
    override val inAppUpdateDismissBtn = "Later"
    override val menuPrivacyPolicy = "Privacy policy"
    override val accountDeleteWebLinkBtn = "Web deletion & privacy guide"
    override val aiErrorServerBusy = "The AI server is experiencing temporary high demand. Please wait a few seconds and tap Retry."
    override val aiErrorTimeout = "AI analysis timed out. Please check your connection and tap Retry."
    override val aiErrorQuotaExceeded = "The AI service quota has been reached for now. Please try again later or use offline triage."
    override val aiErrorContentBlocked = "The AI could not process this photo under safety guidelines. Please capture a clear photo of the crop leaf only."
    override val aiErrorResponseStopped = "The AI response stopped unexpectedly. Your photo is kept - please tap Retry."
    override val aiErrorPermissionOrConfig = "Online AI is currently unavailable due to a service configuration or permission restriction. Offline checks remain available."
    override val aiErrorUnsupportedRegion = "Online AI analysis is not available in this server region right now."
    override val aiErrorInvalidResponse = "Received an unreadable response from the AI service. Please tap Retry."
    override val aiErrorSessionReset = "The AI connection state reset unexpectedly. Please tap Retry."
    override val aiErrorOnDeviceUnavailable = "On-device AI model is not available on this phone. Please connect to the internet and retry."
    override val aiErrorNetwork = "Network connection was interrupted. Check your internet connection and tap Retry."
    override val aiErrorUnexpectedTransient = "An unexpected temporary AI error occurred. Your photo is still selected - please tap Retry."
    override val aiErrorOutOfMemory = "This photo was too large for available device memory. Please retake or pick a smaller photo."
    override val scanPhotoLoadError = "Couldn't read that photo. Please try picking another photo or taking a new picture."
    override val scanPhotoMemoryError = "Low device memory while loading this photo. Please try again."
    override val scanSaveFailedTitle = "Diagnosis ready, but saving to History failed"
    override val scanSavePermissionDeniedDesc = "Cloud save was rejected by server rules or permissions. Your diagnosis above stays visible."
    override val scanSaveGenericDesc = "Could not save this scan to cloud history right now. Your diagnosis stays visible - tap Retry Save."
    override val scanRetrySaveBtn = "Retry Save"
    override val scanSaveSuccessToast = "Saved to History."
    override val debugLastErrorMenuTitle = "Last Error (Debug)"
    override val debugLastErrorSheetTitle = "Last Scan Error (Debug)"
    override val debugLastErrorEmpty = "No scan errors recorded in this session."
    override val debugLastErrorClearBtn = "Clear"
    override val resultAskOfficerProduct = "Ask your nearest Krishi officer which product to use"
    override val nearbyDaeWebsiteBtn = "Open dae.gov.bd"
    override val weatherRiskEarlyEstimateLabel = "Early estimate"
    override val menuTermsOfUse = "Terms of Use"
    override val legalOfflineBadge = "Available offline"
    override val legalDraftBadge = "Draft"
    override val legalOpenWebBtn = "Open web page"
    override val legalEffectiveDateLabel = "Effective date"
    override val legalVersionLabel = "Version"
    override val legalEntityLabel = "Operated by"
    override val legalCloseBtn = "Close"
    override val consentTitle = "Welcome"
    override val consentSubtitle = "Before you continue, please agree to the Terms of Use and Privacy Policy. Crop photos are analysed by AI. Results are guidance, not professional advice."
    override val consentSummaryHeading = "Plain-language summary"
    override val consentBulletCollect = "We store your Google sign-in details (name, email, ID), crop photos, notes, farm & reminder records, and permitted coarse or nearby location."
    override val consentBulletAiPhotos = "Online crop scans send photos and notes to Gemini via Firebase AI Logic; weather and map lookups use MET Norway and OpenStreetMap."
    override val consentBulletNotProfessional = "AI and offline screening are not professional advice and can be wrong - consult a Krishi officer (or 16123) and always follow product labels."
    override val consentBulletDiagnostics = "Crash reports and analytics stay OFF by default unless you enable the optional toggle below."
    override val consentBulletDeleteAnytime = "You can delete your account along with all cloud and local data anytime inside the app."
    override val consentDocsHint = "Read the full policies (available offline):"
    override val consentAgreeCheckboxLabel = "I have read and agree to the Terms of Use and Privacy Policy"
    override val consentAnalyticsToggleLabel = "Share anonymous crash reports and usage to improve the app."
    override val consentAnalyticsToggleSub = "Optional - excludes photos, notes, names, and exact GPS."
    override val consentAcceptContinueBtn = "Agree and continue"
    override val consentTermsLinkLabel = "Terms of Use"
    override val consentPrivacyLinkLabel = "Privacy Policy"
    override val consentDeclineBtn = "Decline"
    override val consentDeclineDialogTitle = "You need to accept to use the app"
    override val consentDeclineDialogBody = "Without accepting the Terms of Use and Privacy Policy, HealthyCropping cannot proceed to sign in or run crop tools."
    override val consentReviewAgainBtn = "Review again"
    override val consentExitAppBtn = "Exit app"
    override val menuTermsAndPrivacy = "Terms & privacy"
    override val drawerOpenMenuDesc = "Open navigation menu"
    override val drawerLanguageTitle = "Language"
    override val menuAbout = "About"
    override val syncNowDesc = "Sync data"
    override val drawerDefaultUserName = "Farmer"
    override val termsPrivacyTitle = "Terms & Privacy"
    override val termsPrivacyAcceptedVersionFmt = "Accepted terms version: v%d"
    override val termsPrivacyAcceptedDateFmt = "Accepted on: %s"
    override val termsPrivacyAnalyticsTitle = "Optional diagnostics"
    override val termsPrivacyWithdrawTitle = "Withdraw consent?"
    override val termsPrivacyWithdrawDesc = "Deletes your account and all data permanently."
    override val termsPrivacyWithdrawBtn = "Delete account & data"
    override val fontLicensesBtn = "Font licenses"
    override val fontLicensesDialogTitle = "Open-Source Font Licenses (SIL OFL 1.1)"
    override val fontLicensesKalpurushTitle = "Kalpurush (Bangla)"
    override val fontLicensesGoogleSansFlexTitle = "Google Sans Flex (English)"
    override val aboutTitle = "About"
    override val aboutBackDesc = "Back"
    override val aboutAccountSectionTitle = "Account"
    override val aboutFarmsSectionTitle = "My farms"
    override val aboutTotalFarmsLabel = "Total farms"
    override val aboutCropLabel = "Crop"
    override val aboutAreaLabel = "Area"
    override val aboutStageLabel = "Growth stage"
    override val aboutAreaNotSet = "Not set"
    override val aboutAppInfoSectionTitle = "App & licences"
    override val aboutVersionTitle = "App version"
    override val aboutVersionValueFmt = "Version %s (%d)"
    override val aboutFontLicensesTitle = "Font licences"
    override val aboutFontLicensesSubtitle = "Kalpurush & Google Sans Flex - SIL OFL 1.1"
    override val aboutWeatherCreditTitle = "Weather data from MET Norway"
    override val aboutWeatherLicenseLink = "CC BY 4.0 licence"
    override val aboutWeatherLicenseDesc = "Open CC BY 4.0 licence in browser"
    override val feedTitle = "Agri Feed"
    override val feedOpenDesc = "Open Agri Feed & risk alerts"
    override val feedSearchHint = "Search farm news & alerts…"
    override val feedSearchDesc = "Search news"
    override val feedSavedFilterDesc = "Saved articles"
    override val feedSavedEmptyTitle = "No saved articles yet"
    override val feedSavedEmptySubtitle = "Bookmark any article to keep it handy here."
    override val feedCatForYou = "For You"
    override val feedCatBdAgri = "Bangladesh Agri"
    override val feedCatPesticideTech = "Pesticide Tech"
    override val feedCatCropRisks = "Crop Risks"
    override val feedRiskBannerTitleFmt = "Risk Alert: %s in %s"
    override val feedRiskBannerDetailFmt = "Temp %d°C • Humidity %d%% • Rain %.1f mm"
    override val feedRiskFogBlightReason = "Fog & late blight risk high"
    override val feedRiskRainReasonFmt = "Heavy rain expected (%.1f mm)"
    override val feedRiskHumidityReasonFmt = "High humidity (%d%%) fungal risk"
    override val feedRiskWindReasonFmt = "Strong wind (%.1f m/s) - avoid spraying"
    override val feedRiskNotifEnabledChip = "All alerts on"
    override val feedRiskEnableNotifBtn = "Enable alerts"
    override val feedReadFullArticleBtn = "Read full article"
    override val feedShareBtn = "Share"
    override val feedBookmarkBtn = "Save"
    override val feedBookmarkedBtn = "Saved"
    override val feedLikeDesc = "Like article"
    override val feedUnlikeDesc = "Remove like"
    override val feedMoreDesc = "More options"
    override val feedOfflineBanner = "Showing saved offline headlines"
    override val feedLoadErrorMessage = "Could not load live agricultural news right now. Check your internet connection and retry."
    override val feedEmptyTitle = "No matching stories"
    override val feedEmptySubtitle = "Try another category or pull down to refresh."
    override val feedRetryBtn = "Retry"
    override val feedJustNow = "Just now"
    override val feedMinutesAgoFmt = "%sm ago"
    override val feedHoursAgoFmt = "%sh ago"
    override val feedDaysAgoFmt = "%sd ago"
    override val feedNotifUnifiedHint = "Reminders, weather risks & feed alerts share one permission."
}
