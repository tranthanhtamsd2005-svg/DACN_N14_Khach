package com.homemate.homemate_api.danhmuc;

import java.util.List;

import org.springframework.stereotype.Service;

@Service
public class DanhMucService {

    private final DanhMucRepository repository;

    public DanhMucService(DanhMucRepository repository) {
        this.repository = repository;
    }

    public List<DanhMucResponse> getMainCategories() {
        return repository.findMainCategories();
    }
}
