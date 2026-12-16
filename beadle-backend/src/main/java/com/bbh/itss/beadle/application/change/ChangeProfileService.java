package com.bbh.itss.beadle.application.change;

import com.bbh.itss.beadle.application.Audited;
import com.bbh.itss.beadle.application.ReadOnly;
import com.bbh.itss.beadle.application.UseCase;
import com.bbh.itss.beadle.application.change.port.in.ChangeProfileView;
import com.bbh.itss.beadle.application.change.port.in.ChangeProfilesUseCase;
import com.bbh.itss.beadle.application.change.port.out.ChangeProductsPort;
import com.bbh.itss.beadle.application.change.port.out.ChangeProfileRepositoryPort;
import com.bbh.itss.beadle.application.user.IsAdmin;
import com.bbh.itss.beadle.application.user.IsAdminOrUser;
import com.bbh.itss.beadle.application.user.UserDepartmentResolver;
import com.bbh.itss.beadle.domain.change.ChangeProduct;
import com.bbh.itss.beadle.domain.change.ChangeProfile;
import com.bbh.itss.beadle.domain.change.ChangeProfileSummary;
import com.bbh.itss.beadle.domain.change.ChangeTemplate;
import com.bbh.itss.beadle.domain.change.TaskDetails;
import com.bbh.itss.beadle.domain.shared.ValidationProblems;
import lombok.RequiredArgsConstructor;
import org.springframework.security.access.AccessDeniedException;

import java.util.List;

import static com.bbh.itss.beadle.domain.audit.Action.CHANGE_PROFILE_UPDATED;
import static com.bbh.itss.beadle.domain.change.ChangeTemplate.suggestedFor;
import static com.bbh.itss.beadle.domain.change.TaskDetails.suggestedTasks;
import static com.bbh.itss.beadle.domain.change.TaskDetails.validateTasks;

@UseCase
@RequiredArgsConstructor
public class ChangeProfileService implements ChangeProfilesUseCase {

    private final ChangeProfileRepositoryPort profiles;
    private final ChangeProductsPort products;
    private final UserDepartmentResolver userDepartmentResolver;

    @Override
    @ReadOnly
    @IsAdmin
    public List<ChangeProfileSummary> list() {
        return profiles.summaries();
    }

    @Override
    @ReadOnly
    @IsAdminOrUser
    public ChangeProfileView get(long productId) {
        ChangeProduct product = products.get(productId);
        if (product != null && !userDepartmentResolver.getAllowedBusinessServices().contains(product.businessServiceId())) {
          throw new AccessDeniedException("Access Denied");
        }
        return profiles.find(productId).map(profile -> view(product, profile)).orElseGet(() -> suggested(product));
    }

    private static ChangeProfileView suggested(ChangeProduct product) {
        ChangeTemplate template = suggestedFor(product.name(), product.ownerTeam());
        return ChangeProfileView.builder().productId(product.id()).productName(product.name()).template(template)
                .tasks(suggestedTasks(product.name(), template.assignmentGroup())).build();
    }

    @Override
    @Audited(CHANGE_PROFILE_UPDATED)
    @IsAdmin
    public ChangeProfileView save(long productId, Long version, ChangeTemplate template, List<TaskDetails> tasks) {
        ChangeProduct product = products.get(productId);
        ValidationProblems problems = new ValidationProblems();
        template.validate(problems.at("template"));
        validateTasks(tasks, problems);
        problems.throwIfAny();
        ChangeProfile changed = profiles.find(productId).map(stored -> stored.change(version, template, tasks))
                .orElseGet(() -> ChangeProfile.create(productId, template, tasks));
        return view(product, profiles.save(changed));
    }

    private static ChangeProfileView view(ChangeProduct product, ChangeProfile profile) {
        return new ChangeProfileView(product.id(), product.name(), profile.version(), profile.updatedAt(),
                profile.template(), profile.tasks());
    }
}
