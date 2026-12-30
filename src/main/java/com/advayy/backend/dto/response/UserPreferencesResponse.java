package com.advayy.backend.dto.response;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.List;

@Data
@NoArgsConstructor
@AllArgsConstructor
public class UserPreferencesResponse {
    private List<String> favoriteStoreIds;
    private List<String> watchlistProductIds;
}
