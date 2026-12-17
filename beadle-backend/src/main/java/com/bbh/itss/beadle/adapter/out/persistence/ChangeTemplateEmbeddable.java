package com.bbh.itss.beadle.adapter.out.persistence;

import com.bbh.itss.beadle.domain.change.ChangeTemplate;
import com.bbh.itss.beadle.domain.change.ChangeTemplate.PrivilegedAccess;
import com.bbh.itss.beadle.domain.change.ChangeTemplate.PrivilegedUser;
import jakarta.persistence.Column;
import jakarta.persistence.Embeddable;
import jakarta.persistence.Enumerated;
import org.hibernate.annotations.EmbeddedColumnNaming;

import java.math.BigDecimal;
import java.util.List;

import static com.bbh.itss.beadle.adapter.RecordMapper.map;
import static jakarta.persistence.EnumType.STRING;

@Embeddable
public record ChangeTemplateEmbeddable(
        String jiraProjectKey,
        String requestedFor,
        String requestedBy,
        @Column(name = "REQUEST_BUSINESS_SERVICE") String businessService,
        String assignmentGroup,
        String category,
        String assignedTo,
        @Enumerated(STRING) @Column(name = "CHANGE_TYPE") ChangeTemplate.Type type,
        String configurationItem,
        String affectedClients,
        String usersAffected,
        @Column(name = "AI_GENERATED_CODE") String aiGeneratedCode,
        ApproversEmbeddable approvers,
        Boolean downtime,
        @Column(name = "DOWNTIME_DURATION", precision = 5, scale = 2) BigDecimal downtimeDuration,
        @EmbeddedColumnNaming("TIMING_%s") TimingEmbeddable timing,
        PlanningEmbeddable planning,
        PrivilegedAccessEmbeddable privilegedAccess,
        @EmbeddedColumnNaming("RISK_%s") RiskAssessmentEmbeddable riskAssessment,
        String secureCodingTicket,
        SecureCodingEmbeddable secureCoding) {

    static ChangeTemplateEmbeddable of(ChangeTemplate template) {
        return map(template, ChangeTemplateEmbeddable.class);
    }

    static List<PrivilegedUserEmbeddable> usersOf(ChangeTemplate template) {
        return template.privilegedAccess().users().stream()
                .map(user -> map(user, PrivilegedUserEmbeddable.class)).toList();
    }

    ChangeTemplate toDomain(List<PrivilegedUserEmbeddable> users) {
        return map(ChangeTemplate.class, new Stored(new PrivilegedAccess(privilegedAccess.required(),
                users.stream().map(user -> map(user, PrivilegedUser.class)).toList(),
                privilegedAccess.actionDetails())), this);
    }

    private record Stored(PrivilegedAccess privilegedAccess) {
    }

    @Embeddable
    public record ApproversEmbeddable(@Column(name = "L1_MANAGER") String l1Manager,
                                      @Column(name = "L2_MANAGER") String l2Manager, String businessApprover) {
    }

    @Embeddable
    public record TimingEmbeddable(String installationStart, Integer installationHours, Integer validationHours) {
    }

    @Embeddable
    public record PlanningEmbeddable(String testSummary, String implementationPlan, String validationPlan,
                                     String backoutPlan, String firstUsePlan) {
    }

    @Embeddable
    public record PrivilegedAccessEmbeddable(@Column(name = "PRIVILEGED_ACCESS_REQUIRED") Boolean required,
                                             @Column(name = "ACTION_DETAILS") String actionDetails) {
    }

    @Embeddable
    public record PrivilegedUserEmbeddable(@Column(name = "USER_NAME") String user,
                                           @Column(name = "ACCOUNT_NAME") String account) {
    }

    @Embeddable
    public record SecureCodingEmbeddable(String apoNumber, String bitbucketUrl, String artifactLink,
                                         String qcApplicationLink) {
    }

    @Embeddable
    public record RiskAssessmentEmbeddable(String bbhWorkgroups, String changeComplexity, String bbhUsers,
                                           String validationComplexity, String bbhApplications,
                                           String backoutTesting, String clientsOutsideBbh, String platformStatus,
                                           String businessImpact) {
    }
}
