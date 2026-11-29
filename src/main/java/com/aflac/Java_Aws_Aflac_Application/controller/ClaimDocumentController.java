package com.aflac.Java_Aws_Aflac_Application.controller;

import com.aflac.Java_Aws_Aflac_Application.dto.ClaimDocumentResponse;
import com.aflac.Java_Aws_Aflac_Application.service.ClaimDocumentService;
import com.aflac.Java_Aws_Aflac_Application.service.ClaimDocumentService.DownloadedFile;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;

import java.util.List;

@RestController
@RequestMapping("/claims/{claimId}/documents")
@RequiredArgsConstructor
public class ClaimDocumentController {

    private final ClaimDocumentService claimDocumentService;

    @PostMapping(consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    public ResponseEntity<ClaimDocumentResponse> uploadDocument(
            @PathVariable Long claimId,
            @RequestParam("file") MultipartFile file) {
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(claimDocumentService.uploadDocument(claimId, file));
    }

    @GetMapping
    public ResponseEntity<List<ClaimDocumentResponse>> getDocuments(@PathVariable Long claimId) {
        return ResponseEntity.ok(claimDocumentService.getDocumentsByClaimId(claimId));
    }

    @GetMapping("/{docId}/download")
    public ResponseEntity<byte[]> downloadDocument(
            @PathVariable Long claimId,
            @PathVariable Long docId) {
        DownloadedFile downloaded = claimDocumentService.downloadDocument(claimId, docId);
        return ResponseEntity.ok()
                .header(HttpHeaders.CONTENT_DISPOSITION, "attachment; filename=\"" + downloaded.fileName() + "\"")
                .contentType(MediaType.parseMediaType(downloaded.contentType()))
                .body(downloaded.data());
    }

    @DeleteMapping("/{docId}")
    public ResponseEntity<Void> deleteDocument(
            @PathVariable Long claimId,
            @PathVariable Long docId) {
        claimDocumentService.deleteDocument(claimId, docId);
        return ResponseEntity.noContent().build();
    }
}