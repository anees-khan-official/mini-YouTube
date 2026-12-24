package com.videoplatform.repository;

import com.videoplatform.entity.Category;
import com.videoplatform.entity.ProcessingStatus;
import com.videoplatform.entity.StreamingStatus;
import com.videoplatform.entity.Video;
import java.util.Collection;
import java.util.List;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.transaction.annotation.Transactional;

public interface VideoRepository extends JpaRepository<Video, Long> {

    /**
     * The catalogue and search. An unknown length counts as one minute, so it is not a short.
     * lower(title) matches the trigram index created in V1.
     */
    @EntityGraph(attributePaths = "uploadedBy")
    @Query("""
            select v from Video v
            where v.streamingStatus = :status and v.category in :categories
              and coalesce(v.durationSeconds, 60) >= :from and coalesce(v.durationSeconds, 60) < :below
              and lower(v.title) like :pattern escape '\\'
            """)
    Page<Video> find(@Param("status") StreamingStatus status,
            @Param("categories") Collection<Category> categories, @Param("from") long from,
            @Param("below") long below, @Param("pattern") String pattern, Pageable pageable);

    /** The same list with the most viewed first. The pageable must be unsorted. */
    @EntityGraph(attributePaths = "uploadedBy")
    @Query("""
            select v from Video v
            where v.streamingStatus = :status and v.category in :categories
              and coalesce(v.durationSeconds, 60) >= :from and coalesce(v.durationSeconds, 60) < :below
              and lower(v.title) like :pattern escape '\\'
            order by (select count(w) from VideoView w where w.video = v) desc, v.createdAt desc, v.id desc
            """)
    Page<Video> findTrending(@Param("status") StreamingStatus status,
            @Param("categories") Collection<Category> categories, @Param("from") long from,
            @Param("below") long below, @Param("pattern") String pattern, Pageable pageable);

    @EntityGraph(attributePaths = "uploadedBy")
    List<Video> findByIdIn(Collection<Long> ids);

    @EntityGraph(attributePaths = "uploadedBy")
    Page<Video> findByUploadedById(Long userId, Pageable pageable);

    @EntityGraph(attributePaths = "uploadedBy")
    Page<Video> findByUploadedByIdAndStreamingStatus(Long userId, StreamingStatus status, Pageable pageable);

    long countByUploadedByIdAndStreamingStatus(Long userId, StreamingStatus status);

    List<Video> findByThumbnailPathIsNull();

    @Transactional
    @Modifying(clearAutomatically = true)
    @Query("update Video v set v.thumbnailPath = :path, v.durationSeconds = :duration where v.id = :id")
    int setMediaInfo(@Param("id") Long id, @Param("path") String path, @Param("duration") Long duration);

    List<Video> findByProcessingStatusIn(List<ProcessingStatus> statuses);

    @Transactional
    @Modifying(clearAutomatically = true)
    @Query("""
            update Video v set v.processingStatus = :status, v.streamingStatus = :streaming,
                   v.processingError = :error
            where v.id = :id
            """)
    int setStatus(@Param("id") Long id, @Param("status") ProcessingStatus status,
            @Param("streaming") StreamingStatus streaming, @Param("error") String error);
}
