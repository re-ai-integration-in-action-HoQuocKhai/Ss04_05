package com.example.etlworkflow.dto;

public record IncidentExtraction(
    String orderCode,
    String licensePlate,
    String incidentType,
    String urgency
) {}
