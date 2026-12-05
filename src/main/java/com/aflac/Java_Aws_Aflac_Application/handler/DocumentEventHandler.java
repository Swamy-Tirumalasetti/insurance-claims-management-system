package com.aflac.Java_Aws_Aflac_Application.handler;

import com.amazonaws.services.lambda.runtime.Context;
import com.amazonaws.services.lambda.runtime.LambdaLogger;
import com.amazonaws.services.lambda.runtime.RequestHandler;
import com.amazonaws.services.lambda.runtime.events.S3Event;
import com.amazonaws.services.lambda.runtime.events.models.s3.S3EventNotification;
import java.net.URLDecoder;
import java.nio.charset.StandardCharsets;
import java.util.Set;

public class DocumentEventHandler implements RequestHandler<S3Event, String> {

    private static final Set<String> ALLOWED_EXTENSIONS = Set.of("pdf", "png", "jpg", "jpeg");
    private static final long MAX_FILE_SIZE_BYTES = 10L * 1024 * 1024;

    @Override
    public String handleRequest(S3Event s3Event, Context context) {
        LambdaLogger logger = context.getLogger();

        for (S3EventNotification.S3EventNotificationRecord record : s3Event.getRecords()) {
            String eventId = record.getResponseElements() != null
                    ? record.getResponseElements().getxAmzRequestId()
                    : "unknown";
            String bucketName = record.getS3().getBucket().getName();
            String objectKey = URLDecoder.decode(
                    record.getS3().getObject().getKey(), StandardCharsets.UTF_8);
            long fileSize = record.getS3().getObject().getSizeAsLong();

            logger.log("Processing S3 Event ID: " + eventId + " | Bucket: " + bucketName + " | Key: " + objectKey + " | Size: " + fileSize + " bytes\n");

            if (!isValidExtension(objectKey)) {
                logger.log("VALIDATION FAILED: Unsupported file extension for key: " + objectKey + "\n");
                return "REJECTED_INVALID_TYPE";
            }

            if (fileSize > MAX_FILE_SIZE_BYTES) {
                logger.log("VALIDATION FAILED: File exceeds 10MB limit (" + fileSize + " bytes)\n");
                return "REJECTED_FILE_TOO_LARGE";
            }

            logger.log("DOCUMENT VALIDATED: Ready for claim processing -> " + objectKey + "\n");
        }

        return "PROCESSED_SUCCESS";
    }

    private boolean isValidExtension(String key) {
        int lastDot = key.lastIndexOf('.');
        if (lastDot == -1 || lastDot == key.length() - 1) {
            return false;
        }
        String ext = key.substring(lastDot + 1).toLowerCase();
        return ALLOWED_EXTENSIONS.contains(ext);
    }
}