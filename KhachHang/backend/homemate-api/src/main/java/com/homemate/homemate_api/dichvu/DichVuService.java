package com.homemate.homemate_api.dichvu;

import java.text.Normalizer;
import java.util.List;
import java.util.Locale;

import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.web.server.ResponseStatusException;

@Service
public class DichVuService {
    private static final int SEARCH_LIMIT = 30;
    private static final int MAX_QUERY_LENGTH = 100;

    private final DichVuRepository repository;

    public DichVuService(DichVuRepository repository) {
        this.repository = repository;
    }

    public List<DichVuResponse> getByCategory(String categoryCode) {
        if (!repository.activeCategoryExists(categoryCode)) {
            throw new ResponseStatusException(HttpStatus.NOT_FOUND, "Danh mục không tồn tại hoặc đã ngừng hoạt động");
        }
        return repository.findByCategory(categoryCode);
    }

    public DichVuResponse getByCode(String serviceCode) {
        return repository.findByCode(serviceCode)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND,
                        "Dịch vụ không tồn tại hoặc đã ngừng hoạt động"));
    }

    public List<DichVuResponse> search(String query) {
        if (query == null || query.isBlank() || query.strip().length() > MAX_QUERY_LENGTH
                || query.codePoints().anyMatch(Character::isISOControl)) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Từ khóa tìm kiếm không hợp lệ");
        }
        String normalizedKeyword = normalize(query.strip());
        if (normalizedKeyword.codePoints().noneMatch(Character::isLetterOrDigit)) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Từ khóa tìm kiếm không hợp lệ");
        }
        return repository.search(normalizedKeyword, SEARCH_LIMIT);
    }

    static String normalize(String value) {
        String lower = value.toLowerCase(Locale.ROOT).replace('đ', 'd');
        return Normalizer.normalize(lower, Normalizer.Form.NFD)
                .replaceAll("\\p{M}+", "");
    }
}
