package com.bbh.itss.beadle.domain.change;

import com.bbh.itss.beadle.domain.shared.ValidationProblems;
import lombok.Builder;
import lombok.Getter;
import lombok.RequiredArgsConstructor;

import java.math.BigDecimal;
import java.util.List;
import java.util.regex.Pattern;

import static com.bbh.itss.beadle.domain.change.ChangeTemplate.Type.STANDARD;
import static com.bbh.itss.beadle.domain.shared.Text.abbreviateBytes;
import static java.util.Locale.ROOT;
import static java.util.Objects.requireNonNullElse;
import static org.apache.commons.lang3.BooleanUtils.isTrue;
import static org.apache.commons.lang3.ObjectUtils.getIfNull;
import static org.apache.commons.lang3.StringUtils.defaultIfBlank;
import static org.apache.commons.lang3.StringUtils.defaultString;
import static org.apache.commons.lang3.StringUtils.trim;
import static org.apache.commons.lang3.StringUtils.trimToNull;
import static org.apache.commons.lang3.StringUtils.upperCase;

@Builder(toBuilder = true)
public record ChangeTemplate(String jiraProjectKey, String requestedFor, String requestedBy, String businessService,
                             String assignmentGroup, String category, String assignedTo, Type type, String release,
                             String configurationItem, String incident, String directBusinessService, String problem,
                             String risk, String affectedClients, String usersAffected, String aiGeneratedCode,
                             Approvers approvers, Boolean downtime, BigDecimal downtimeDuration, Timing timing,
                             Planning planning, PrivilegedAccess privilegedAccess, RiskAssessment riskAssessment,
                             String secureCodingTicket, SecureCoding secureCoding) {

    public static final String JIRA_KEY = "^[A-Z][A-Z0-9_]{0,9}$";
    public static final String JIRA_KEY_MESSAGE = "must be a Jira project key such as CERT: up to 10 upper case"
            + " letters, digits or _, starting with a letter";
    public static final String TIME_OF_DAY = "^([01][0-9]|2[0-3]):[0-5][0-9]$";
    public static final String TIME_OF_DAY_MESSAGE = "must be a time of day such as 18:00";
    public static final int GROUP_MAX = 200;
    public static final int NAME_MAX = 100;
    public static final int NUMBER_MAX = 40;
    public static final int TEXT_MAX = 2000;
    public static final int MAX_HOURS = 72;
    public static final int MAX_DOWNTIME_HOURS = 168;
    public static final int MAX_PRIVILEGED_USERS = 7;
    public static final BigDecimal QUARTER = new BigDecimal("0.25");
    public static final String REQUIRED = "is required";
    public static final List<String> CATEGORIES = List.of("Application", "Hardware", "Infrastructure",
            "System Software", "Network", "Telecom", "Data Amendment", "Desktop Software", "Storage", "Facilities",
            "Other", "Database");

    public static final String TEST_SUMMARY = """
            Unit, smoke, regression and performance tests and the security scans of the release \
            pipeline passed on QC.""";
    public static final String IMPLEMENTATION_PLAN = """
            1. Carry out the change tasks in the order listed.
            2. Run the smoke tests of the release pipeline against production.
            3. Confirm with the business owner and close the change tasks.""";
    public static final String VALIDATION_PLAN = """
            Run the smoke tests of the release pipeline against production and check the monitoring of the \
            product.""";
    public static final String BACKOUT_PLAN = """
            Redeploy the previous release from Nexus with the same deployment job and confirm with the \
            smoke tests.""";
    public static final String FIRST_USE_PLAN = "The business owner confirms the first use of the release in"
            + " production.";

    private static final Pattern JIRA_KEY_PATTERN = Pattern.compile(JIRA_KEY);
    private static final Pattern TIME_OF_DAY_PATTERN = Pattern.compile(TIME_OF_DAY);

    @Getter
    @RequiredArgsConstructor
    public enum Type {
        STANDARD("Standard"), EMERGENCY("Emergency"), BUSINESS_CRITICAL("Business Critical"), MODEL("Model");

        private final String label;
    }

    public ChangeTemplate {
        jiraProjectKey = upperCase(trimToNull(jiraProjectKey), ROOT);
        requestedFor = trimToNull(requestedFor);
        requestedBy = trimToNull(requestedBy);
        businessService = trimToNull(businessService);
        assignmentGroup = trimToNull(assignmentGroup);
        category = trimToNull(category);
        assignedTo = trimToNull(assignedTo);
        release = trimToNull(release);
        configurationItem = trimToNull(configurationItem);
        incident = trimToNull(incident);
        directBusinessService = trimToNull(directBusinessService);
        problem = trimToNull(problem);
        affectedClients = trimToNull(affectedClients);
        usersAffected = trimToNull(usersAffected);
        aiGeneratedCode = trimToNull(aiGeneratedCode);
        approvers = getIfNull(approvers, Approvers.NONE);
        downtime = isTrue(downtime);
        downtimeDuration = downtime ? downtimeDuration : null;
        privilegedAccess = getIfNull(privilegedAccess, PrivilegedAccess.NONE);
        riskAssessment = getIfNull(riskAssessment, RiskAssessment.DEFAULTS);
        risk = riskAssessment.risk();
        secureCodingTicket = trimToNull(secureCodingTicket);
        secureCoding = getIfNull(secureCoding, SecureCoding.NONE);
    }

    public static ChangeTemplate suggestedFor(String name, String ownerTeam) {
        return builder().jiraProjectKey(jiraKeyOf(name))
                .assignmentGroup(abbreviateBytes(defaultIfBlank(trim(ownerTeam), name + " Support"), GROUP_MAX))
                .category(CATEGORIES.get(0)).type(STANDARD).configurationItem(abbreviateBytes(name, GROUP_MAX))
                .timing(Timing.SUGGESTED)
                .planning(Planning.SUGGESTED).build();
    }

    public static String jiraKeyOf(String name) {
        String letters = defaultString(name).toUpperCase(ROOT).replaceAll("[^A-Z0-9]", "");
        return letters.length() <= 6 ? letters : letters.substring(0, 4);
    }

    public static boolean isJiraKey(String key) {
        return key != null && JIRA_KEY_PATTERN.matcher(key).matches();
    }

    public ChangeTemplate releasedAs(String fixVersion) {
        return release != null ? this : toBuilder().release(fixVersion).build();
    }

    public ChangeTemplate openedBy(String user, String businessServiceName) {
        return toBuilder().requestedFor(getIfNull(requestedFor, user)).requestedBy(getIfNull(requestedBy, user))
                .businessService(getIfNull(businessService, businessServiceName))
                .assignedTo(getIfNull(assignedTo, user)).build();
    }

    public ChangeTemplate withSupportApprover(String supportApprover) {
      return toBuilder().approvers(approvers.withSupportApprover(supportApprover)).build();
    }

    public ChangeTemplate edited(ChangeTemplate changes) {
        return changes.toBuilder().jiraProjectKey(jiraProjectKey).type(type).timing(timing).secureCoding(secureCoding)
                .build();
    }

    /** What ProTech holds now. The downtime duration is Beadle's own: ProTech does not hand it back. */
    public ChangeTemplate synced(ChangeTemplate remote) {
        return edited(remote.toBuilder().downtimeDuration(getIfNull(remote.downtimeDuration, downtimeDuration))
                .build());
    }

    public void validate(ValidationProblems problems) {
        problems.require("jiraProjectKey", jiraProjectKey, REQUIRED)
                .require("assignmentGroup", assignmentGroup, REQUIRED)
                .require("category", category, REQUIRED)
                .require("type", type, REQUIRED)
                .require("configurationItem", configurationItem, REQUIRED)
                .require("timing", timing, REQUIRED)
                .require("planning", planning, REQUIRED);
        if (jiraProjectKey != null && !isJiraKey(jiraProjectKey)) {
            problems.add("jiraProjectKey", JIRA_KEY_MESSAGE);
        }
        if (category != null && !CATEGORIES.contains(category)) {
            problems.add("category", "must be one of " + String.join(", ", CATEGORIES));
        }
        problems.fits("requestedFor", requestedFor, GROUP_MAX)
                .fits("requestedBy", requestedBy, GROUP_MAX)
                .fits("businessService", businessService, NAME_MAX)
                .fits("assignmentGroup", assignmentGroup, GROUP_MAX)
                .fits("assignedTo", assignedTo, GROUP_MAX)
                .fits("release", release, NAME_MAX)
                .fits("configurationItem", configurationItem, GROUP_MAX)
                .fits("incident", incident, NUMBER_MAX)
                .fits("directBusinessService", directBusinessService, GROUP_MAX)
                .fits("problem", problem, NUMBER_MAX)
                .fits("affectedClients", affectedClients, TEXT_MAX)
                .fits("usersAffected", usersAffected, TEXT_MAX)
                .fits("aiGeneratedCode", aiGeneratedCode, NAME_MAX)
                .fits("secureCodingTicket", secureCodingTicket, NUMBER_MAX);
        approvers.validate(problems.at("approvers"));
        if (timing != null) {
            timing.validate(problems.at("timing"));
        }
        if (planning != null) {
            planning.validate(problems.at("planning"));
        }
        privilegedAccess.validate(problems.at("privilegedAccess"));
        riskAssessment.validate(problems.at("riskAssessment"));
        secureCoding.validate(problems.at("secureCoding"));
        if (downtime) {
          between(problems, "downtimeDuration", downtimeDuration, 1, MAX_DOWNTIME_HOURS);
        }
    }

    public record Approvers(String l1Manager, String l2Manager, String businessApprover, String supportApprover) {

        public static final Approvers NONE = new Approvers(null, null, null, null);

        public Approvers {
            l1Manager = trimToNull(l1Manager);
            l2Manager = trimToNull(l2Manager);
            businessApprover = trimToNull(businessApprover);
            supportApprover = trimToNull(supportApprover);
        }

        public Approvers withSupportApprover(String supportApprover) {
          return new Approvers(l1Manager, l2Manager, businessApprover, supportApprover);
        }

        void validate(ValidationProblems problems) {
            problems.fits("l1Manager", l1Manager, GROUP_MAX)
                    .fits("l2Manager", l2Manager, GROUP_MAX)
                    .fits("businessApprover", businessApprover, GROUP_MAX)
                    .fits("supportApprover", supportApprover, GROUP_MAX);
        }
    }

    public record Timing(String installationStart, Integer installationHours, Integer validationHours) {

        public static final Timing SUGGESTED = new Timing("18:00", 2, 1);

        public Timing {
            installationStart = trimToNull(installationStart);
        }

        void validate(ValidationProblems problems) {
            problems.require("installationStart", installationStart, REQUIRED)
                    .require("installationHours", installationHours, REQUIRED)
                    .require("validationHours", validationHours, REQUIRED);
            if (installationStart != null && !TIME_OF_DAY_PATTERN.matcher(installationStart).matches()) {
                problems.add("installationStart", TIME_OF_DAY_MESSAGE);
            }
            between(problems, "installationHours", installationHours, 1, MAX_HOURS);
            between(problems, "validationHours", validationHours, 0, MAX_HOURS);
        }
    }

    public record Planning(String testSummary, String implementationPlan, String validationPlan,
                           String backoutPlan, String firstUsePlan) {

        public static final Planning SUGGESTED = new Planning(TEST_SUMMARY, IMPLEMENTATION_PLAN, VALIDATION_PLAN,
                BACKOUT_PLAN, FIRST_USE_PLAN);

        public Planning {
            testSummary = trimToNull(testSummary);
            implementationPlan = trimToNull(implementationPlan);
            validationPlan = trimToNull(validationPlan);
            backoutPlan = trimToNull(backoutPlan);
            firstUsePlan = trimToNull(firstUsePlan);
        }

        void validate(ValidationProblems problems) {
            problems.require("testSummary", testSummary, REQUIRED)
                    .require("implementationPlan", implementationPlan, REQUIRED)
                    .require("validationPlan", validationPlan, REQUIRED)
                    .require("backoutPlan", backoutPlan, REQUIRED)
                    .require("firstUsePlan", firstUsePlan, REQUIRED)
                    .fits("testSummary", testSummary, TEXT_MAX)
                    .fits("implementationPlan", implementationPlan, TEXT_MAX)
                    .fits("validationPlan", validationPlan, TEXT_MAX)
                    .fits("backoutPlan", backoutPlan, TEXT_MAX)
                    .fits("firstUsePlan", firstUsePlan, TEXT_MAX);
        }
    }

    public record PrivilegedAccess(Boolean required, List<PrivilegedUser> users, String actionDetails) {

        public static final PrivilegedAccess NONE = new PrivilegedAccess(false, List.of());

        public PrivilegedAccess {
            required = isTrue(required);
            users = requireNonNullElse(users, List.<PrivilegedUser>of()).stream().toList();
            actionDetails = required ? trimToNull(actionDetails) : null;
        }

        public PrivilegedAccess(Boolean required, List<PrivilegedUser> users) {
            this(required, users, null);
        }

        void validate(ValidationProblems problems) {
            if (!required && !users.isEmpty()) {
                problems.add("users", "must be empty when the change needs no privileged access");
            }
            if (required && users.isEmpty()) {
                problems.add("users", "add the users who need privileged access");
            }
            if (users.size() > MAX_PRIVILEGED_USERS) {
                problems.add("users", "may list at most " + MAX_PRIVILEGED_USERS + " users");
            }
            problems.fits("actionDetails", actionDetails, TEXT_MAX);
            for (int index = 0; index < users.size(); index++) {
                PrivilegedUser user = users.get(index);
                if (user == null) {
                    problems.add("users[" + index + "]", REQUIRED);
                } else {
                    problems.at("users[" + index + "]").require("user", user.user(), REQUIRED)
                            .require("account", user.account(), REQUIRED)
                            .fits("user", user.user(), GROUP_MAX)
                            .fits("account", user.account(), GROUP_MAX);
                }
            }
        }
    }

    public record PrivilegedUser(String user, String account) {

        public PrivilegedUser {
            user = trimToNull(user);
            account = trimToNull(account);
        }
    }

    private static void between(ValidationProblems problems, String field, Number hours, int min, int max) {
        if (hours == null) {
            return;
        }
        BigDecimal value = new BigDecimal(hours.toString());
        if (value.compareTo(BigDecimal.valueOf(min)) < 0 || value.compareTo(BigDecimal.valueOf(max)) > 0) {
            problems.add(field, "must be between " + min + " and " + max + " hours");
        }
    }
}
