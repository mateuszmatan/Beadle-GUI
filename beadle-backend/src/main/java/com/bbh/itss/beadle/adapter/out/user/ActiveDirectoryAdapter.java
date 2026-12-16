package com.bbh.itss.beadle.adapter.out.user;

import com.bbh.itss.beadle.application.user.port.out.ActiveDirectoryPort;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

import java.util.Optional;

@Component
@RequiredArgsConstructor
public class ActiveDirectoryAdapter implements ActiveDirectoryPort {

  @Override
  public Optional<String> getDepartmentName() {
    return Optional.of("Fund Accounting"); //TODO will be implemented in BEAD-83
  }
}
