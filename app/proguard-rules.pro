# JNI exports in speech.cpp depend on this class and native method names.
-keep class mx.mexicotv.player.SmartSpeech {
    native <methods>;
}
# Preserve native method signatures throughout the app.
-keepclasseswithmembernames,includedescriptorclasses class * {
    native <methods>;
}
# ML Kit and Media3 ship their own consumer rules.
