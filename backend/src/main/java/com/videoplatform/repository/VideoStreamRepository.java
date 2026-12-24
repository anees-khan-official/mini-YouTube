package com.videoplatform.repository;

import com.videoplatform.entity.VideoStream;
import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.transaction.annotation.Transactional;

public interface VideoStreamRepository extends JpaRepository<VideoStream, Long> {

    List<VideoStream> findByVideoIdOrderByBitrate(Long videoId);

    @Transactional
    @Modifying(clearAutomatically = true)
    @Query("delete from VideoStream s where s.video.id = :videoId")
    void deleteAllForVideo(@Param("videoId") Long videoId);
}
