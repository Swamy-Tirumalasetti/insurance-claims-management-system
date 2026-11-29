package com.aflac.Java_Aws_Aflac_Application.service;

import com.aflac.Java_Aws_Aflac_Application.dto.ClaimDocumentResponse;
import com.aflac.Java_Aws_Aflac_Application.entity.Claim;
import com.aflac.Java_Aws_Aflac_Application.entity.ClaimDocument;
import com.aflac.Java_Aws_Aflac_Application.repository.ClaimDocumentRepository;
import com.aflac.Java_Aws_Aflac_Application.repository.ClaimRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.multipart.MultipartFile;
import software.amazon.awssdk.core.ResponseBytes;
import software.amazon.awssdk.core.sync.RequestBody;
import software.amazon.awssdk.services.s3.S3Client;
import software.amazon.awssdk.services.s3.model.DeleteObjectRequest;
import software.amazon.awssdk.services.s3.model.GetObjectRequest;
import software.amazon.awssdk.services.s3.model.GetObjectResponse;
import software.amazon.awssdk.services.s3.model.PutObjectRequest;

import java.io.IOException;
import java.util.List;
import java.util.UUID;

@Service
@RequiredArgsConstructor
public class ClaimDocumentService {

    private final S3Client s3Client;
    private final ClaimRepository claimRepository;
    private final ClaimDocumentRepository claimDocumentRepository;

    @Value("${aws.bucket.name}")
    private String bucketName;

    @Transactional
    public ClaimDocumentResponse uploadDocument(Long claimId, MultipartFile file) {
        Claim claim = claimRepository.findById(claimId)
                .orElseThrow(() -> new RuntimeException("Claim not found with id: " + claimId));

        if (file.isEmpty()) {
            throw new IllegalArgumentException("Cannot upload an empty file");
        }

        String originalFilename = file.getOriginalFilename() != null ? file.getOriginalFilename() : "document.pdf";
        String s3Key = "claims/" + claimId + "/" + UUID.randomUUID() + "-" + originalFilename;

        try {
            PutObjectRequest putRequest = PutObjectRequest.builder()
                    .bucket(bucketName)
                    .key(s3Key)
                    .contentType(file.getContentType())
                    .build();

            s3Client.putObject(putRequest, RequestBody.fromInputStream(file.getInputStream(), file.getSize()));
        } catch (IOException e) {
            throw new RuntimeException("Failed to read uploaded file stream", e);
        }

        ClaimDocument document = ClaimDocument.builder()
                .fileName(originalFilename)
                .s3Bucket(bucketName)
                .s3Key(s3Key)
                .processingStatus("UPLOADED")
                .claim(claim)
                .build();

        ClaimDocument saved = claimDocumentRepository.save(document);
        return toResponse(saved);
    }

    @Transactional(readOnly = true)
    public List<ClaimDocumentResponse> getDocumentsByClaimId(Long claimId) {
        if (!claimRepository.existsById(claimId)) {
            throw new RuntimeException("Claim not found with id: " + claimId);
        }
        return claimDocumentRepository.findByClaimId(claimId)
                .stream()
                .map(this::toResponse)
                .toList();
    }

    @Transactional(readOnly = true)
    public DownloadedFile downloadDocument(Long claimId, Long docId) {
        ClaimDocument document = getDocumentForClaim(claimId, docId);

        GetObjectRequest getRequest = GetObjectRequest.builder()
                .bucket(document.getS3Bucket())
                .key(document.getS3Key())
                .build();

        ResponseBytes<GetObjectResponse> objectBytes = s3Client.getObjectAsBytes(getRequest);
        String contentType = objectBytes.response().contentType() != null
                ? objectBytes.response().contentType()
                : "application/octet-stream";

        return new DownloadedFile(document.getFileName(), contentType, objectBytes.asByteArray());
    }

    @Transactional
    public void deleteDocument(Long claimId, Long docId) {
        ClaimDocument document = getDocumentForClaim(claimId, docId);

        DeleteObjectRequest deleteRequest = DeleteObjectRequest.builder()
                .bucket(document.getS3Bucket())
                .key(document.getS3Key())
                .build();

        s3Client.deleteObject(deleteRequest);
        claimDocumentRepository.delete(document);
    }

    private ClaimDocument getDocumentForClaim(Long claimId, Long docId) {
        ClaimDocument document = claimDocumentRepository.findById(docId)
                .orElseThrow(() -> new RuntimeException("Document not found with id: " + docId));

        if (!document.getClaim().getId().equals(claimId)) {
            throw new IllegalArgumentException("Document " + docId + " does not belong to claim " + claimId);
        }
        return document;
    }

    private ClaimDocumentResponse toResponse(ClaimDocument doc) {
        return new ClaimDocumentResponse(
                doc.getId(),
                doc.getFileName(),
                doc.getS3Bucket(),
                doc.getS3Key(),
                doc.getProcessingStatus(),
                doc.getClaim().getId()
        );
    }

    public record DownloadedFile(String fileName, String contentType, byte[] data) {}
}