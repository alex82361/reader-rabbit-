# ProGuard rules — Reader Rabbit 1st Grade Android port
# Optimized for image-heavy assets: keep entry points, manifest-driven
# asset/scene classes, and strip unused code aggressively.

# Application entry point.
-keep class com.readerrabbit.game.ReaderRabbitActivity { <methods>; }
-keep class com.readerrabbit.game.GameCanvasView { <methods>; }

# Asset & scene packages (manifest-driven, must not be obfuscated away).
-keepnames class com.readerrabbit.assets.AssetLoader
-keepnames class com.readerrabbit.assets.SoundManager
-keepnames class com.readerrabbit.scenes.SceneManager
-keepnames class com.readerrabbit.scenes.Scene
-keepnames class com.readerrabbit.scenes.MenuScene
-keepnames class com.readerrabbit.scenes.LetterGameScene
-keepnames class com.readerrabbit.game.*

# AndroidX framework.
-keep class androidx.appcompat.** { <methods>; }
-keep class androidx.core.** { <methods>; }
-keep class androidx.activity.** { <methods>; }

# Optimization flags.
-allowandroidshield
-allowapk
-discountcase
-dontpreopt
-dontskip
-dontuspreciseclassnames
