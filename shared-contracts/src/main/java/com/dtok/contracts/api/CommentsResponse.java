package com.dtok.contracts.api;

import java.util.List;

public record CommentsResponse(List<CommentResponse> comments) {
}
