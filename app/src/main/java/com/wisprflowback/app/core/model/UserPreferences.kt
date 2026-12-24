package com.wisprflowback.app.core.model

enum class ThemeMode(val label: String) {
    SYSTEM("System"),
    LIGHT("Light"),
    DARK("Dark")
}

enum class OverlaySize(val dp: Int, val label: String) {
    COMPACT(46, "Compact"),
    NORMAL(54, "Default"),
    LARGE(62, "Large")
}

/**
 * Default package names excluded for privacy and trust on first install.
 * Users can remove or add any installed app at any time.
 */
object DefaultExcludedPackages {
    val packages: Set<String> = setOf(
        "com.android.vending",
        "com.google.android.apps.walletnfcrel",
        "com.google.android.apps.nbu.paisa.user", // Google Pay
        "com.phonepe.app",
        "net.one97.paytm",
        "com.dreamplug.androidapp", // CRED
        "com.sbi.lotusintouch",
        "com.snapwork.hdfc",
        "com.csam.icici.bank.imobile",
        "com.axis.mobile",
        "com.msf.kbank.mobile",
        "com.x8bit.bitwarden",
        "com.onepassword.android",
        "com.lastpass.lpandroid",
        "keepass2android.keepass2android",
        "com.dashlane"
    )
}

data class UserPreferences(
    val onboardingCompleted: Boolean = false,
    val calibrationCompleted: Boolean = false,
    val serviceEnabled: Boolean = false,
    val servicePaused: Boolean = false,
    val dictationLanguageCode: String = SupportedLanguages.AUTO_CODE,
    val ttsLanguageCode: String = SupportedLanguages.AUTO_CODE,
    val autoDetectLanguage: Boolean = true,
    val preferHinglishHandling: Boolean = true,
    val englishTtsVoiceName: String? = null,
    val hindiTtsVoiceName: String? = null,
    val ttsSpeed: Float = 1.0f,
    val useCloudTts: Boolean = false,
    val offlineModeOnly: Boolean = false,
    val llmCleanupEnabled: Boolean = true,
    val llmEndpointUrl: String = "",
    val llmApiKey: String = "",
    val historyEnabled: Boolean = true,
    val cloudSyncOptIn: Boolean = false,
    val hapticsEnabled: Boolean = true,
    val themeMode: ThemeMode = ThemeMode.SYSTEM,
    val overlaySize: OverlaySize = OverlaySize.NORMAL,
    val overlayPositionX: Int = -1,
    val overlayPositionY: Int = -1,
    val excludedPackages: Set<String> = DefaultExcludedPackages.packages
)
