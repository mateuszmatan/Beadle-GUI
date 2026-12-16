package com.bbh.itss.beadle.adapter.in.web;

import com.bbh.itss.beadle.adapter.Mirrors;
import com.bbh.itss.beadle.application.catalog.port.in.ProductCommand;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

import static com.bbh.itss.beadle.domain.catalog.ProductDetails.NAME_MAX;
import static com.bbh.itss.beadle.domain.catalog.ProductDetails.OWNER_TEAM_MAX;

public record ProductRequest(@NotBlank @Size(max = NAME_MAX) String name, Long businessServiceId,
                             @Size(max = OWNER_TEAM_MAX) String ownerTeam,
                             @Email @Size(max = 320) String contactEmail, Long version)
        implements Mirrors<ProductCommand> {
}
