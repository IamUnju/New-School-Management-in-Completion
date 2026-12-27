package com.schoolmanagement.shared.web;

import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;

import java.util.Set;

/**
 * Builds safe Pageable instances: caps the page size and only allows whitelisted sort properties,
 * so clients cannot sort on arbitrary (possibly unindexed or sensitive) columns.
 */
public final class PageRequests {

    public static final int DEFAULT_SIZE = 20;
    public static final int MAX_SIZE = 200;

    private PageRequests() {
    }

    public static Pageable of(Pageable requested, Set<String> allowedSort, Sort defaultSort) {
        int size = requested.isPaged() ? Math.min(Math.max(requested.getPageSize(), 1), MAX_SIZE) : DEFAULT_SIZE;
        int page = requested.isPaged() ? Math.max(requested.getPageNumber(), 0) : 0;
        Sort sort = Sort.by(requested.getSort().stream()
                .filter(order -> allowedSort.contains(order.getProperty()))
                .toList());
        return PageRequest.of(page, size, sort.isSorted() ? sort : defaultSort);
    }
}
