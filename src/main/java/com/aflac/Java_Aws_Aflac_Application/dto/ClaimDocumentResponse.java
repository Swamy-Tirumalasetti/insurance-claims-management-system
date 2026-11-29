package com.aflac.Java_Aws_Aflac_Application.dto;

public record ClaimDocumentResponse(
        Long id,
        String fileName,
        String s3Bucket,
        String s3Key,
        String processingStatus,
        Long claimId
) {}