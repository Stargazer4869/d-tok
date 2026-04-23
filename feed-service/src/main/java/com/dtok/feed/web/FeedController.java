package com.dtok.feed.web;

import com.dtok.contracts.api.FeedResponse;
import com.dtok.contracts.model.FeedMode;
import com.dtok.feed.service.FeedQueryService;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/feed")
public class FeedController {

    private final FeedQueryService feedQueryService;

    public FeedController(FeedQueryService feedQueryService) {
        this.feedQueryService = feedQueryService;
    }

    @GetMapping
    public FeedResponse getFeed(
            @RequestHeader("X-User-Id") String userId,
            @RequestParam(name = "mode", defaultValue = "FOR_YOU") FeedMode mode,
            @RequestParam(name = "cursor", required = false) String cursor,
            @RequestParam(name = "limit", defaultValue = "10") int limit
    ) {
        return feedQueryService.getFeed(userId, mode, cursor, Math.min(limit, 25));
    }
}
