package com.bbh.itss.beadle.adapter.in.startup;

import com.bbh.itss.beadle.application.CallContext;
import com.bbh.itss.beadle.application.CallContext.Scope;
import com.bbh.itss.beadle.application.catalog.port.in.BusinessServicesUseCase;
import com.bbh.itss.beadle.application.catalog.port.in.ProductCommand;
import com.bbh.itss.beadle.application.catalog.port.in.ProductsUseCase;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.boot.autoconfigure.condition.ConditionalOnBooleanProperty;
import org.springframework.stereotype.Component;

import java.util.List;

import static com.bbh.itss.beadle.application.CallContext.actingAs;
import static java.util.Locale.ROOT;

@Component
@ConditionalOnBooleanProperty("beadle.demo-data")
@RequiredArgsConstructor
@Slf4j
public class DemoProducts implements ApplicationRunner {

    static final List<DemoProduct> CATALOGUE = List.of(
            new DemoProduct( "DocSense", "AI Lab", "AI Lab Engineering"),
            new DemoProduct( "Advisor Assistant", "AI Lab", "AI Lab Engineering"),
            new DemoProduct( "DealFlow", "Capital Partners", "Private Equity Technology"),
            new DemoProduct( "LP Portal", "Capital Partners", "Investor Reporting"),
            new DemoProduct( "Access Hub", "Corporate Technology", "Identity and Access"),
            new DemoProduct( "CertScanner", "Corporate Technology", "Technology Architecture"),
            new DemoProduct( "Safekeeping Ledger", "Custody", "Custody Platform"),
            new DemoProduct( "Corporate Actions", "Custody", "Asset Servicing"),
            new DemoProduct( "Payments Hub", "Fund Services", "Payments Engineering"),
            new DemoProduct( "NAV Calculator", "Fund Services", "Fund Accounting"));

    private final ProductsUseCase products;
    private final BusinessServicesUseCase businessServices;

    @Override
    public void run(ApplicationArguments args) {
      SecurityRunner.runAsAdmin(() -> createData(args));
    }

    private void createData(ApplicationArguments args) {
      if (!products.list(null).isEmpty()) {
        return;
      }
      try (Scope ignored = actingAs(CallContext.STARTUP)) {
        CATALOGUE.forEach(demo -> products.create(new ProductCommand(demo.name(),
          businessService(demo.businessService()), demo.team(),
          demo.team().toLowerCase(ROOT).replaceAll("[^a-z]+", "-") + "@bbh.com", null)));
      }
      log.info("Created the {} demo products", CATALOGUE.size());
    }

    private long businessService(String name) {
        return businessServices.list().stream().filter(businessService -> businessService.name().equalsIgnoreCase(name))
                .findFirst().orElseGet(() -> businessServices.create(name)).id();
    }

    record DemoProduct(String name, String businessService, String team) {
    }
}
