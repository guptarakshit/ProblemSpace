package com.problemspace.category;

/** What the API returns, kept separate from the entity so a table change doesn't silently change the API. */
public record CategoryResponse(Long id, String slug, String name) {

    static CategoryResponse from(Category category) {
        return new CategoryResponse(category.getId(), category.getSlug(), category.getName());
    }
}
