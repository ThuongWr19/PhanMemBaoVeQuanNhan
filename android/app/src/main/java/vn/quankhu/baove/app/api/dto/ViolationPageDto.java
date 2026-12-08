package vn.quankhu.baove.app.api.dto;

import java.util.List;

public class ViolationPageDto {
    public List<ViolationListItemDto> content;
    public int page;
    public int size;
    public long totalElements;
    public int totalPages;
}