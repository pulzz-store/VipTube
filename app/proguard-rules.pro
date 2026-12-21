# Required rules for NewPipeExtractor (Rhino JS engine)
-keep class org.mozilla.javascript.** { *; }
-keep class org.mozilla.classfile.ClassFileWriter
-dontwarn org.mozilla.javascript.tools.**
-keepattributes *Annotation*,Signature,InnerClasses,EnclosingMethod
