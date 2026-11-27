package com.homemate.homemate_api.khuvuc;

import java.util.List;

import org.springframework.stereotype.Service;

@Service
public class KhuVucService {
    private final KhuVucRepository repository;

    public KhuVucService(KhuVucRepository repository) {
        this.repository = repository;
    }

    public List<KhuVucResponse> getActiveRegions() {
        return repository.findActive();
    }
}
