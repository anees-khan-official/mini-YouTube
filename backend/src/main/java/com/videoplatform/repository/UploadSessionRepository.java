package com.videoplatform.repository;

import com.videoplatform.entity.UploadSession;
import java.time.Instant;
import java.util.List;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;

public interface UploadSessionRepository extends JpaRepository<UploadSession, UUID> {

    long countByUserIdAndVideoIdIsNull(Long userId);

    List<UploadSession> findByUserId(Long userId);

    List<UploadSession> findByCreatedAtBefore(Instant time);
}
