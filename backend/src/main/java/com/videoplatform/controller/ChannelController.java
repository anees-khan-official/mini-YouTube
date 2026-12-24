package com.videoplatform.controller;

import com.videoplatform.dto.ChannelResponse;
import com.videoplatform.dto.PageResponse;
import com.videoplatform.dto.VideoResponse;
import com.videoplatform.service.ChannelService;
import com.videoplatform.service.VideoService;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/users")
@Tag(name = "Channels")
public class ChannelController {

    private final ChannelService channels;
    private final VideoService videos;

    ChannelController(ChannelService channels, VideoService videos) {
        this.channels = channels;
        this.videos = videos;
    }

    @GetMapping("/search")
    public PageResponse<ChannelResponse> search(@RequestParam String query,
            @RequestParam(defaultValue = "0") int page, @RequestParam(defaultValue = "12") int size) {
        return channels.search(query, page, size);
    }

    @GetMapping("/{id}")
    public ChannelResponse channel(@PathVariable Long id) {
        return channels.get(id);
    }

    @GetMapping("/{id}/videos")
    public PageResponse<VideoResponse> channelVideos(@PathVariable Long id,
            @RequestParam(defaultValue = "0") int page, @RequestParam(defaultValue = "12") int size) {
        return videos.channelVideos(id, page, size);
    }
}
