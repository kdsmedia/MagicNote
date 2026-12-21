// Same Firebase project as android/app/google-services.json (magicnotes-32d73).
// MagicNaskah uses the Web app registration because Firebase JS runs in the WebView.
window.CINEPROMPT_FIREBASE_CONFIG = {
    apiKey: "AIzaSyA1M8_i2PPYGxCboEu1qljPCRqkhtxHqPU",
    authDomain: "magicnotes-32d73.firebaseapp.com",
    projectId: "magicnotes-32d73",
    storageBucket: "magicnotes-32d73.firebasestorage.app",
    messagingSenderId: "538547754639",
    appId: "1:538547754639:web:af0d7cdc16bbbb395482fa"
};

try {
    if (!window.CINEPROMPT_DEFAULT_SCRIPT_API_KEY && window.AltoNative &&
        typeof window.AltoNative.getDefaultScriptApiKey === 'function') {
        window.CINEPROMPT_DEFAULT_SCRIPT_API_KEY = window.AltoNative.getDefaultScriptApiKey() || '';
    }
} catch (error) {
    console.warn('Native default API key unavailable:', error);
}
