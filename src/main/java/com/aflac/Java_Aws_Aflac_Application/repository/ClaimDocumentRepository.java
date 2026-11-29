package com.aflac.Java_Aws_Aflac_Application.repository;

import com.aflac.Java_Aws_Aflac_Application.entity.ClaimDocument;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface ClaimDocumentRepository extends JpaRepository<ClaimDocument, Long> {

    List<ClaimDocument> findByClaimId(Long claimId);
}
