# Keep kotlinx.serialization, Room, Glance & PDFBox rules clean
-keepattributes *Annotation*, InnerClasses, Signature
-dontwarn java.awt.**
-dontwarn javax.imageio.**
-dontwarn org.bouncycastle.**
-dontwarn com.tom_roush.pdfbox.**
-keep class com.tom_roush.pdfbox.** { *; }
-keep class com.tom_roush.fontbox.** { *; }

# Keep @Serializable models & generated $serializer companions
-keep,includedescriptorclasses class app.cadence.android.data.local.db.entity.** { *; }
-keep,includedescriptorclasses class app.cadence.android.data.parser.** { *; }
