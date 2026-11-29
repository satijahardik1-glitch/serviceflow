package com.serviceflow.web;

import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;

/** limit/offset pagination (the API contract), adapted to Spring Data's Pageable. */
public final class OffsetPageRequest implements Pageable {

    private final long offset;
    private final int limit;
    private final Sort sort;

    private OffsetPageRequest(long offset, int limit, Sort sort) {
        this.offset = offset;
        this.limit = limit;
        this.sort = sort;
    }

    public static Pageable of(int limit, int offset, Sort sort) {
        if (limit < 1 || limit > 200) throw ApiException.unprocessable("limit must be between 1 and 200");
        if (offset < 0) throw ApiException.unprocessable("offset must be 0 or greater");
        return new OffsetPageRequest(offset, limit, sort);
    }

    @Override public int getPageNumber() { return (int) (offset / limit); }
    @Override public int getPageSize() { return limit; }
    @Override public long getOffset() { return offset; }
    @Override public Sort getSort() { return sort; }
    @Override public Pageable next() { return new OffsetPageRequest(offset + limit, limit, sort); }
    @Override public Pageable previousOrFirst() { return new OffsetPageRequest(Math.max(0, offset - limit), limit, sort); }
    @Override public Pageable first() { return new OffsetPageRequest(0, limit, sort); }
    @Override public Pageable withPage(int pageNumber) { return new OffsetPageRequest((long) pageNumber * limit, limit, sort); }
    @Override public boolean hasPrevious() { return offset > 0; }
}
