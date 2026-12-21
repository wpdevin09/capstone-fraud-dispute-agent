package com.capstone.frauddispute.domain;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import java.util.List;

public record CaseIntake(
        @NotNull CaseChannel channel,
        @NotBlank @Size(max = 64) String customerRef,
        @NotNull AccountAgeBand accountAgeBand,
        Boolean customerPresent,
        @NotBlank @Size(max = 2000) String statement,
        @NotEmpty @Size(max = 20) List<@Valid TransactionInfo> transactions,
        @NotNull @Valid ClaimInfo claim,
        @Size(max = 10) List<@Valid AttachmentMeta> attachmentsMetadata) {
}
