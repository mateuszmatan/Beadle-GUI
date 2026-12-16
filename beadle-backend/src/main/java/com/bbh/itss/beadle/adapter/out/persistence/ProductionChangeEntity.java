package com.bbh.itss.beadle.adapter.out.persistence;

import com.bbh.itss.beadle.adapter.out.persistence.ChangeTemplateEmbeddable.PrivilegedUserEmbeddable;
import com.bbh.itss.beadle.domain.change.ApprovalRole;
import com.bbh.itss.beadle.domain.change.ApprovalState;
import com.bbh.itss.beadle.domain.change.ChangeState;
import com.bbh.itss.beadle.domain.change.ChangeTask;
import com.bbh.itss.beadle.domain.change.ChangeTemplate;
import com.bbh.itss.beadle.domain.change.ChangeUpdate;
import com.bbh.itss.beadle.domain.change.ProductionChange;
import jakarta.persistence.CollectionTable;
import jakarta.persistence.Column;
import jakarta.persistence.ElementCollection;
import jakarta.persistence.Embeddable;
import jakarta.persistence.Entity;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.OneToMany;
import jakarta.persistence.OrderBy;
import jakarta.persistence.OrderColumn;
import jakarta.persistence.Table;
import lombok.NoArgsConstructor;
import org.hibernate.annotations.EmbeddedColumnNaming;

import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;

import static com.bbh.itss.beadle.adapter.RecordMapper.map;
import static jakarta.persistence.CascadeType.ALL;
import static jakarta.persistence.EnumType.STRING;
import static jakarta.persistence.GenerationType.IDENTITY;
import static java.util.function.Function.identity;
import static java.util.stream.Collectors.toMap;
import static lombok.AccessLevel.PROTECTED;

@Entity
@Table(name = "BEADLE_PRODUCTION_CHANGE")
@NoArgsConstructor(access = PROTECTED)
public class ProductionChangeEntity extends AuditedEntity {

    @Id
    @GeneratedValue(strategy = IDENTITY)
    private Long id;

    @Column(name = "CHANGE_NUMBER", updatable = false)
    private String number;

    private Long productId;
    private String productName;

    private Long businessServiceId;
    private String businessServiceName;
    private String openedBy;
    private String fixVersion;
    private ScheduleEmbeddable schedule;
    private String shortDescription;
    private String description;

    private ChangeTemplateEmbeddable template;

    @Column(name = "SUPPORT_APPROVER")
    private String supportApprover;

    @ElementCollection
    @CollectionTable(name = "BEADLE_PRODUCTION_CHANGE_PRIVILEGED_USER", joinColumns = @JoinColumn(name = "CHANGE_ID"))
    @OrderColumn(name = "POSITION")
    private List<PrivilegedUserEmbeddable> privilegedUsers = new ArrayList<>();

    private List<String> epicKeys;
    private List<String> storyKeys;
    private String url;

    @OneToMany(mappedBy = "change", cascade = ALL, orphanRemoval = true)
    @OrderBy("taskOrder")
    private List<ProductionChangeTaskEntity> tasks = new ArrayList<>();

    @Enumerated(STRING)
    private ChangeState state;

    @ElementCollection
    @CollectionTable(name = "BEADLE_PRODUCTION_CHANGE_STAGE", joinColumns = @JoinColumn(name = "CHANGE_ID"))
    @OrderColumn(name = "POSITION")
    private List<StageEmbeddable> workflow = new ArrayList<>();

    @ElementCollection
    @CollectionTable(name = "BEADLE_PRODUCTION_CHANGE_APPROVAL", joinColumns = @JoinColumn(name = "CHANGE_ID"))
    @OrderColumn(name = "POSITION")
    private List<ApprovalEmbeddable> approvals = new ArrayList<>();

    private Instant syncedAt;

    @EmbeddedColumnNaming("UPDATE_%s")
    private UpdateEmbeddable update;

    @Column(name = "INCIDENT_NUMBER") String incident;

    String directBusinessService;

    @Column(name = "RELEASE_NAME") String release;

    @Column(name = "PROBLEM_NUMBER") String problem;

    private long editedVersion;

    ProductionChangeEntity(ProductionChange change) {
        number = change.number();
        createdAt(change.createdAt());
        apply(change);
    }

    ProductionChangeEntity update(ProductionChange change) {
        if (!change.unappliedIn(toDomain()).isEmpty()) {
            editedVersion = change.editedVersion() < editedVersion ? change.editedVersion() : version() + 1;
        }
        touch();
        return apply(change);
    }

    private ProductionChangeEntity apply(ProductionChange change) {
        productId = change.productId();
        productName = change.productName();
        businessServiceId = change.businessServiceId();
        businessServiceName = change.businessServiceName();
        supportApprover = change.template().approvers().supportApprover();
        openedBy = change.openedBy();
        fixVersion = change.fixVersion();
        schedule = map(change.schedule(), ScheduleEmbeddable.class);
        shortDescription = change.shortDescription();
        description = change.description();
        template = ChangeTemplateEmbeddable.of(change.template());
        incident = change.template().incident();
        directBusinessService = change.template().directBusinessService();
        release = change.template().release();
        problem = change.template().problem();
        replace(privilegedUsers, ChangeTemplateEmbeddable.usersOf(change.template()));
        epicKeys = change.epicKeys();
        storyKeys = change.storyKeys();
        url = change.url();
        state = change.state();
        replace(workflow, change.workflow().stream().map(step -> map(step, StageEmbeddable.class)).toList());
        replace(approvals, change.approvals().stream().map(approval -> map(approval, ApprovalEmbeddable.class))
                .toList());
        syncedAt = change.syncedAt();
        update = map(change.update(), UpdateEmbeddable.class);
        replaceTasks(change.tasks());
        return this;
    }

    ChangeTemplate template() {
        return template.toDomain(privilegedUsers).toBuilder()
                 .incident(incident)
                 .release(release)
                 .directBusinessService(directBusinessService)
                 .problem(problem)
                 .build()
                 .withSupportApprover(supportApprover);
    }

    ChangeUpdate update() {
        return update == null || update.status() == null ? null : map(update, ChangeUpdate.class);
    }

    ProductionChange toDomain() {
        return map(ProductionChange.class, this);
    }

    private void replaceTasks(List<ChangeTask> changed) {
        Map<String, ProductionChangeTaskEntity> stored = tasks.stream().filter(task -> task.number() != null)
                .collect(toMap(ProductionChangeTaskEntity::number, identity()));
        List<ProductionChangeTaskEntity> next = new ArrayList<>();
        for (int order = 0; order < changed.size(); order++) {
            ChangeTask task = changed.get(order);
            ProductionChangeTaskEntity kept = stored.get(task.number());
            next.add(kept == null ? new ProductionChangeTaskEntity(this, order, task) : kept.apply(order, task));
        }
        tasks.clear();
        tasks.addAll(next);
    }

    @Embeddable
    public record ScheduleEmbeddable(Instant installationStart, Instant installationEnd, Instant validationStart,
                                     Instant validationEnd, Instant firstUsage, Instant downtimeStart,
                                     Instant downtimeEnd) {
    }

    @Embeddable
    public record StageEmbeddable(@Enumerated(STRING) @Column(name = "STAGE") ChangeState state, Instant enteredAt) {
    }

    @Embeddable
    public record ApprovalEmbeddable(@Enumerated(STRING) @Column(name = "APPROVAL_ROLE") ApprovalRole role,
                                     String approver,
                                     @Enumerated(STRING) @Column(name = "APPROVAL_STATE") ApprovalState state,
                                     @EmbeddedColumnNaming("REMINDER_%s") ReminderEmbeddable reminder) {
    }

    @Embeddable
    public record ReminderEmbeddable(Instant sentAt, List<String> sentTo) {
    }

    @Embeddable
    public record UpdateEmbeddable(@Enumerated(STRING) ChangeUpdate.Status status, Instant requestedAt,
                                   @Column(name = "BUSINESS_SERVICE") String businessServiceName, List<String> fields,
                                   String message, Instant checkedAt) {
    }
}
