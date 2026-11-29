package com.serviceflow.web;

import com.serviceflow.service.PageResult;
import java.util.List;
import org.springframework.http.ResponseEntity;

public final class Responses {
    private Responses() {}

    /** 200 response carrying the page items as the body and the row count in X-Total-Count. */
    public static <T> ResponseEntity<List<T>> paged(PageResult<T> page) {
        return ResponseEntity.ok().header("X-Total-Count", String.valueOf(page.total())).body(page.items());
    }
}
