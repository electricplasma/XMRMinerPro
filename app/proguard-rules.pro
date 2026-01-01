# XMR Miner ProGuard Rules

# Keep Compose specific classes
-keepclassmembers class * extends androidx.compose.runtime.State { *; }

# Keep Model classes for DataStore/Serialization
-keep class com.xmrminer.app.data.MiningConfig { *; }
-keep class com.xmrminer.app.data.LifetimeStats { *; }
-keep class com.xmrminer.app.data.Pool { *; }
-keep class com.xmrminer.app.data.MiningProfile { *; }

# Keep Stratum and Network classes
-keep class com.xmrminer.app.mining.** { *; }

# Keep Service classes
-keep class com.xmrminer.app.service.** { *; }

# Retain line numbers for crash reporting (if integrated)
-keepattributes SourceFile,LineNumberTable

# Optimization settings
-repackageclasses ''
-allowaccessmodification
-optimizations !code/simplification/arithmetic,!field/*,!class/merging/*