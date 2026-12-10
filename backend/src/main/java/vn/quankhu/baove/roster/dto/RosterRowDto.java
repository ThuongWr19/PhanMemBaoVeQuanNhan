package vn.quankhu.baove.roster.dto;

public record RosterRowDto(
        int rowNo,
        String serviceNumber,
        String fullName,
        String birthDate,
        String rank,
        String position,
        String unitCode,
        String phone,
        String error
) {}