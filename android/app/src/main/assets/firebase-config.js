window.CINEPROMPT_FIREBASE_CONFIG = {
    apiKey: "AIzaSyDrepSfOtsRxL_6tHBzmRSCMQD7bZ2y7ck",
    authDomain: "magicnotes-32d73.firebaseapp.com",
    projectId: "magicnotes-32d73",
    storageBucket: "magicnotes-32d73.firebasestorage.app",
    messagingSenderId: "538547754639",
    appId: "1:538547754639:android:f596d30643f531235482fa"
};

try {
    if (!window.CINEPROMPT_DEFAULT_SCRIPT_API_KEY && window.AltoNative &&
        typeof window.AltoNative.getDefaultScriptApiKey === 'function') {
        window.CINEPROMPT_DEFAULT_SCRIPT_API_KEY = window.AltoNative.getDefaultScriptApiKey() || '';
    }
} catch (error) {
    console.warn('Native default API key unavailable:', error);
}
