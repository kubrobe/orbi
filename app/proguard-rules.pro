# Room and Compose ship their own consumer rules. Add app-specific rules here.

# PdfBox-Android (Payme statement import): optional JPEG2000 support is not bundled.
-dontwarn com.gemalto.jp2.**
-keep class com.tom_roush.pdfbox.** { *; }
-keep class com.tom_roush.fontbox.** { *; }
-dontwarn com.tom_roush.**
