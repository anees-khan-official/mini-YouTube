package com.videoplatform.repository;

import com.videoplatform.entity.VideoView;
import org.springframework.data.jpa.repository.JpaRepository;

public interface VideoViewRepository extends JpaRepository<VideoView, Long> {

    long countByVideoId(Long videoId);

    boolean existsByVideoIdAndUserId(Long videoId, Long userId);
}
