package com.rahul.insurance.service;

import com.rahul.insurance.config.AppProperties;
import com.rahul.insurance.dto.DocumentResponse;
import com.rahul.insurance.entity.Claim;
import com.rahul.insurance.entity.ClaimDocument;
import com.rahul.insurance.exception.ApiException;
import com.rahul.insurance.exception.BusinessException;
import com.rahul.insurance.exception.ResourceNotFoundException;
import com.rahul.insurance.repository.ClaimDocumentRepository;
import com.rahul.insurance.security.AuthUser;
import com.rahul.insurance.security.CurrentUser;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.multipart.MultipartFile;

import java.io.IOException;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.HexFormat;
import java.util.List;

/**
 * Claim attachments, with the usual file-upload defences (OWASP file upload cheat sheet):
 *  - size limit and a maximum number of files per claim
 *  - allow-list of types (PDF, PNG, JPG), checked from the file's bytes
 *  - the stored file name is cleaned and given the right extension
 *  - files are always downloaded as attachments, never shown inline
 *  - the same ownership checks as the claim itself
 */
@Service
@RequiredArgsConstructor
@Transactional
public class DocumentService {

    private final ClaimDocumentRepository documentRepository;
    private final ClaimService claimService;
    private final CurrentUser currentUser;
    private final AuditService auditService;
    private final AppProperties props;

    public record Download(String fileName, String contentType, byte[] data) {}

    public DocumentResponse upload(Long claimId, MultipartFile file) {
        AuthUser user = currentUser.get();
        Claim claim = claimService.getAccessibleClaim(claimId);

        if (!user.isStaff() && claim.getStatus() != Claim.ClaimStatus.PENDING
            && claim.getStatus() != Claim.ClaimStatus.UNDER_REVIEW) {
            throw new BusinessException("Documents can only be added while the claim is open");
        }
        if (file == null || file.isEmpty()) {
            throw new BusinessException("Please choose a file to upload");
        }
        if (file.getSize() > props.upload().maxFileBytes()) {
            throw new ApiException(HttpStatus.PAYLOAD_TOO_LARGE,
                "File is too large. The limit is " + (props.upload().maxFileBytes() / (1024 * 1024)) + " MB");
        }
        if (documentRepository.countByClaimId(claimId) >= props.upload().maxFilesPerClaim()) {
            throw new BusinessException("A claim can have at most " + props.upload().maxFilesPerClaim() + " documents");
        }

        byte[] data;
        try {
            data = file.getBytes();
        } catch (IOException e) {
            throw new BusinessException("Could not read the uploaded file");
        }

        FileTypeDetector.FileType type = FileTypeDetector.detect(data)
            .orElseThrow(() -> new ApiException(HttpStatus.UNSUPPORTED_MEDIA_TYPE, "Only PDF, PNG or JPG files are allowed"));

        String sha256 = sha256(data);
        if (documentRepository.existsByClaimIdAndSha256(claimId, sha256)) {
            throw new BusinessException("This file is already attached to the claim");
        }

        ClaimDocument saved = documentRepository.save(ClaimDocument.builder()
            .claim(claim)
            .fileName(safeFileName(file.getOriginalFilename(), type))
            .contentType(type.contentType())
            .sizeBytes(data.length)
            .sha256(sha256)
            .data(data)
            .uploadedBy(user.email())
            .build());

        auditService.record("DOCUMENT_UPLOADED", "Claim", claimId, saved.getFileName() + " (" + data.length + " bytes)");
        return new DocumentResponse(saved.getId(), saved.getFileName(), saved.getContentType(), saved.getSizeBytes(),
            saved.getSha256(), saved.getUploadedBy(), saved.getUploadedAt());
    }

    @Transactional(readOnly = true)
    public List<DocumentResponse> list(Long claimId) {
        claimService.getAccessibleClaim(claimId);
        return documentRepository.listForClaim(claimId);
    }

    public Download download(Long documentId) {
        ClaimDocument doc = documentRepository.findById(documentId)
            .orElseThrow(() -> new ResourceNotFoundException("Document", documentId));
        Long claimId = doc.getClaim().getId();
        claimService.getAccessibleClaim(claimId);
        auditService.record("DOCUMENT_DOWNLOADED", "Claim", claimId, doc.getFileName());
        return new Download(doc.getFileName(), doc.getContentType(), doc.getData());
    }

    /**
     * Keeps only letters, digits, dot, dash and underscore; drops any folder path
     * (stops "../../etc/passwd" tricks); and forces the extension to match the real type.
     */
    static String safeFileName(String original, FileTypeDetector.FileType type) {
        String name = original == null ? "document" : original;
        name = name.replace('\\', '/');
        name = name.substring(name.lastIndexOf('/') + 1);
        int dot = name.lastIndexOf('.');
        if (dot > 0) name = name.substring(0, dot);
        name = name.replaceAll("[^A-Za-z0-9._-]", "_").replaceAll("_+", "_").replaceAll("^[._]+", "");
        if (name.isBlank()) name = "document";
        if (name.length() > 80) name = name.substring(0, 80);
        return name + "." + type.extension();
    }

    private static String sha256(byte[] data) {
        try {
            return HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(data));
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException(e);
        }
    }
}
