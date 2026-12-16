package com.bbh.itss.beadle.adapter.in.web;

import com.bbh.itss.beadle.application.catalog.port.in.ProductCommand;
import com.bbh.itss.beadle.application.catalog.port.in.ProductView;
import com.bbh.itss.beadle.application.catalog.port.in.ProductsUseCase;
import com.bbh.itss.beadle.application.change.port.in.ProductionChangesUseCase;
import com.bbh.itss.beadle.domain.change.JiraProject;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.List;

import static com.bbh.itss.beadle.adapter.RecordMapper.map;
import static com.bbh.itss.beadle.domain.audit.Action.*;
import static org.springframework.http.HttpStatus.NO_CONTENT;
import static org.springframework.http.ResponseEntity.created;
import static org.springframework.web.servlet.support.ServletUriComponentsBuilder.fromCurrentRequestUri;

@RestController
@RequestMapping("/api/products")
@RequiredArgsConstructor
public class ProductController {

  private final ProductionChangesUseCase changes;
  private final ProductsUseCase products;

  @GetMapping
  public List<ProductView> list(@RequestParam(required = false) String search) {
    return products.list(search);
  }

  @GetMapping("/jira/projects")
  public List<JiraProject> projects() {
    return changes.projects();
  }

  @GetMapping("/{id}")
  public ProductView get(@PathVariable long id) {
    return products.get(id);
  }

  @PostMapping
  @AuditedRequest(value = PRODUCT_CREATED, objectKey = "code")
  public ResponseEntity<ProductView> create(@Valid @RequestBody ProductRequest request) {
    ProductView created = products.create(map(request, ProductCommand.class));
    return created(fromCurrentRequestUri().path("/{id}").buildAndExpand(created.id()).toUri()).body(created);
  }

  @PutMapping("/{id}")
  @AuditedRequest(PRODUCT_UPDATED)
  public ProductView update(@PathVariable long id, @Valid @RequestBody ProductRequest request) {
    return products.update(id, map(request, ProductCommand.class));
  }

  @DeleteMapping("/{id}")
  @AuditedRequest(PRODUCT_DELETED)
  @ResponseStatus(NO_CONTENT)
  public void delete(@PathVariable long id) {
    products.delete(id);
  }
}
