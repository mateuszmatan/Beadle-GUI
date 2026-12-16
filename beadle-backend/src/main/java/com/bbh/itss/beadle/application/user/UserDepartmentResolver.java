package com.bbh.itss.beadle.application.user;

import com.bbh.itss.beadle.application.ApplicationService;
import com.bbh.itss.beadle.application.catalog.port.out.BusinessServiceRepositoryPort;
import com.bbh.itss.beadle.application.user.port.out.ActiveDirectoryPort;
import com.bbh.itss.beadle.application.user.port.out.SignedInUserPort;
import com.bbh.itss.beadle.domain.catalog.BusinessService;
import lombok.RequiredArgsConstructor;

import java.util.List;
import java.util.Optional;

@ApplicationService
@RequiredArgsConstructor
public class UserDepartmentResolver {

  private final ActiveDirectoryPort activeDirectoryPort;
  private final BusinessServiceRepositoryPort businessServices;
  private final SignedInUserPort user;

  public Optional<Long> getUserBusinessServiceId() {
    Optional<String> department = activeDirectoryPort.getDepartmentName();
    return department.flatMap(businessServices::findByName).map(BusinessService::id);
  }

  public List<Long> getAllowedBusinessServices() {
    boolean listAllServices = user.isAdmin() || user.isAudit();
    return listAllServices ? businessServices.findAllIds() : getUserBusinessServiceId().stream().toList();
  }
}
