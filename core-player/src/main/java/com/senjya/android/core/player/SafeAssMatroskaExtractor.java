package com.senjya.android.core.player;

import androidx.media3.common.ParserException;
import androidx.media3.common.util.UnstableApi;
import androidx.media3.extractor.ExtractorInput;
import androidx.media3.extractor.text.SubtitleParser;

import java.io.IOException;
import java.util.Arrays;
import java.util.Collections;
import java.util.HashSet;
import java.util.Locale;
import java.util.Objects;
import java.util.Set;

import io.github.peerless2012.ass.media.AssHandler;
import io.github.peerless2012.ass.media.extractor.AssMatroskaExtractor;

@UnstableApi
final class SafeAssMatroskaExtractor extends AssMatroskaExtractor {
    private static final Set<String> FONT_MIME_TYPES = Collections.unmodifiableSet(
            new HashSet<>(Arrays.asList(
                    "font/ttf",
                    "font/otf",
                    "font/sfnt",
                    "font/woff",
                    "font/woff2",
                    "font/collection",
                    "application/font-sfnt",
                    "application/font-woff",
                    "application/x-truetype-font",
                    "application/x-font-truetype",
                    "application/vnd.ms-opentype",
                    "application/x-font-opentype",
                    "application/x-font-otf",
                    "application/x-font-ttf"
            ))
    );

    private final AssFontSession fontSession;
    private final long mediaGeneration;

    private int attachedFileDepth = 0;
    private String attachmentName = null;
    private String attachmentMime = null;
    private byte[] deferredAttachmentData = null;

    SafeAssMatroskaExtractor(
            SubtitleParser.Factory subtitleParserFactory,
            AssHandler assHandler,
            AssFontSession fontSession,
            long mediaGeneration,
            int flags
    ) {
        super(subtitleParserFactory, assHandler, flags);
        this.fontSession = Objects.requireNonNull(fontSession, "fontSession");
        this.mediaGeneration = mediaGeneration;
    }

    @Override
    public void seek(long position, long timeUs) {
        resetAttachmentState();
        super.seek(position, timeUs);
    }

    void resetAttachmentState() {
        attachedFileDepth = 0;
        clearSafeAttachment();
    }

    @Override
    protected void startMasterElement(int id, long contentPosition, long contentSize) {
        if (id == ID_ATTACHED_FILE) {
            attachedFileDepth += 1;
            clearSafeAttachment();
            return;
        }
        super.startMasterElement(id, contentPosition, contentSize);
    }

    @Override
    protected void stringElement(int id, String value) {
        if (id == ID_FILE_NAME) {
            if (attachedFileDepth > 0) {
                attachmentName = value;
            }
            return;
        }
        if (id == ID_FILE_MIME_TYPE) {
            if (attachedFileDepth > 0) {
                attachmentMime = value;
                if (deferredAttachmentData != null && !isFontMimeType(value)) {
                    deferredAttachmentData = null;
                }
            }
            return;
        }
        super.stringElement(id, value);
    }

    @Override
    protected void binaryElement(int id, int contentSize, ExtractorInput input) {
        if (id != ID_FILE_DATA) {
            super.binaryElement(id, contentSize, input);
            return;
        }
        if (contentSize < 0) {
            sneakyThrow(ParserException.createForMalformedContainer(
                    "Matroska attachment payload size overflow: " + contentSize,
                    null
            ));
            return;
        }
        if (contentSize == 0) {
            return;
        }
        boolean shouldRead = attachedFileDepth > 0
                && deferredAttachmentData == null
                && !fontSession.isRetired()
                && (attachmentMime == null || isFontMimeType(attachmentMime))
                && contentSize <= fontSession.maxSingleFontBytes()
                && contentSize <= fontSession.remainingFontBudgetBytes();
        if (!shouldRead) {
            try {
                input.skipFully(contentSize);
            } catch (IOException error) {
                sneakyThrow(error);
            }
            return;
        }
        byte[] data = new byte[contentSize];
        try {
            input.readFully(data, 0, contentSize);
        } catch (IOException error) {
            sneakyThrow(error);
            return;
        }
        if (attachmentName != null && attachmentMime != null) {
            if (!attachmentName.isEmpty() && isFontMimeType(attachmentMime)) {
                fontSession.addFontIfCurrent(mediaGeneration, attachmentName, data);
            }
        } else {
            deferredAttachmentData = data;
        }
    }

    @Override
    protected void endMasterElement(int id) {
        if (id == ID_ATTACHED_FILE) {
            if (attachedFileDepth > 0) {
                attachedFileDepth -= 1;
                if (deferredAttachmentData != null
                        && attachmentName != null
                        && !attachmentName.isEmpty()
                        && isFontMimeType(attachmentMime)) {
                    fontSession.addFontIfCurrent(
                            mediaGeneration,
                            attachmentName,
                            deferredAttachmentData
                    );
                }
                clearSafeAttachment();
            }
            return;
        }
        super.endMasterElement(id);
    }

    private void clearSafeAttachment() {
        attachmentName = null;
        attachmentMime = null;
        deferredAttachmentData = null;
    }

    static boolean isFontMimeType(String mimeType) {
        if (mimeType == null) return false;
        return FONT_MIME_TYPES.contains(mimeType.trim().toLowerCase(Locale.ROOT));
    }

    // AssMatroskaExtractor omits @Throws on element callbacks; rethrow unwrapped for Media3's Loader.
    @SuppressWarnings("unchecked")
    private static <E extends Throwable> void sneakyThrow(Throwable throwable) throws E {
        throw (E) throwable;
    }
}
