package com.homemate.homemate_api.dichvu;

import java.util.List;

import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
public class DichVuController {
    private final DichVuService service;

    public DichVuController(DichVuService service) {
        this.service = service;
    }

    @GetMapping("/api/danh-muc/{maDanhMuc}/dich-vu")
    public List<DichVuResponse> getByCategory(@PathVariable String maDanhMuc) {
        return service.getByCategory(maDanhMuc);
    }

    @GetMapping("/api/dich-vu/tim-kiem")
    public List<DichVuResponse> search(@RequestParam(required = false) String q) {
        return service.search(q);
    }

    @GetMapping("/api/dich-vu/{maDichVu}")
    public DichVuResponse getByCode(@PathVariable String maDichVu) {
        return service.getByCode(maDichVu);
    }
}
