# R8 rules for the Kirkify release build.
# Compose, AndroidX and Kotlin ship their own consumer rules. Phase 1 has no
# reflection-based libraries (no Hilt, no Room, no serialization).

# Keep source file names and line numbers in crash reports while hiding the
# original file name.
-keepattributes SourceFile,LineNumberTable
-renamesourcefileattribute SourceFile
