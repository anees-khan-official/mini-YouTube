package com.videoplatform.service;

import com.videoplatform.dto.ChannelResponse;
import com.videoplatform.dto.PageResponse;
import com.videoplatform.entity.StreamingStatus;
import com.videoplatform.entity.User;
import com.videoplatform.exception.ApiException;
import com.videoplatform.repository.UserRepository;
import com.videoplatform.repository.VideoRepository;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** Public account ("channel") pages and account search. */
@Service
@Transactional(readOnly = true)
public class ChannelService {

    private final UserRepository users;
    private final VideoRepository videos;

    ChannelService(UserRepository users, VideoRepository videos) {
        this.users = users;
        this.videos = videos;
    }

    public PageResponse<ChannelResponse> search(String query, int page, int size) {
        var pageable = PageRequest.of(Math.max(page, 0), Math.clamp(size, 1, 50),
                Sort.by("name", "id"));
        return PageResponse.from(users.searchByName(LikePattern.contains(query), pageable).map(this::toResponse));
    }

    public ChannelResponse get(Long id) {
        return users.findById(id)
                .map(this::toResponse)
                .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "Account not found"));
    }

    private ChannelResponse toResponse(User user) {
        long count = videos.countByUploadedByIdAndStreamingStatus(user.getId(), StreamingStatus.AVAILABLE);
        return new ChannelResponse(user.getId(), user.getName(), user.getAbout(), user.getAvatarUrl(), count,
                user.getCreatedAt());
    }
}
