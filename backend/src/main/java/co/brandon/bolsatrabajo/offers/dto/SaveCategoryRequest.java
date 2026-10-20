package co.brandon.bolsatrabajo.offers.dto;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
public record SaveCategoryRequest(@NotBlank @Size(max=80) String name) {}
