-keepclassmembers class androidx.media3.extractor.mkv.MatroskaExtractor {
    androidx.media3.extractor.ExtractorOutput extractorOutput;
    androidx.media3.common.util.ParsableByteArray subtitleSample;
}
-keep class io.github.peerless2012.ass.media.extractor.AssMatroskaExtractor { *; }

-keepnames class androidx.media3.** extends java.lang.Throwable
-keepnames class okhttp3.** extends java.lang.Throwable
