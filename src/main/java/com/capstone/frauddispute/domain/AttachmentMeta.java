package com.capstone.frauddispute.domain;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record AttachmentMeta(@NotBlank @Size(max = 128) String name, @Size(max = 64) String type, Long sizeBytes) {
}
