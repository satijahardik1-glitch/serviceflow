package com.serviceflow.service;

import java.util.List;

/** A page of results plus the total row count (sent to clients as the X-Total-Count header). */
public record PageResult<T>(List<T> items, long total) {}
