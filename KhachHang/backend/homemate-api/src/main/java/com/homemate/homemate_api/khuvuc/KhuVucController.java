package com.homemate.homemate_api.khuvuc;

import java.util.List;

import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
public class KhuVucController {
    private final KhuVucService service;

    public KhuVucController(KhuVucService service) {
        this.service = service;
    }

    @GetMapping("/api/khu-vuc")
    public List<KhuVucResponse> getActiveRegions() {
        return service.getActiveRegions();
    }
}
