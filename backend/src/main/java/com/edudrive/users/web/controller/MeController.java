package com.edudrive.users.web.controller;

import static com.edudrive.users.web.dto.UserDtos.*;

import com.edudrive.security.AuthenticatedUser;
import com.edudrive.users.application.service.ProfileService;
import com.edudrive.users.application.service.ProfileService.MyProfile;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/v1/me")
@Tag(name = "M1 - Profil")
@SecurityRequirement(name = "bearerAuth")
public class MeController {
  private final ProfileService profiles;

  public MeController(ProfileService profiles) {
    this.profiles = profiles;
  }

  @GetMapping
  @Operation(summary = "Mon profil")
  public MeView get(@AuthenticationPrincipal AuthenticatedUser me) {
    return view(profiles.get(me.id()));
  }

  @PutMapping
  @Operation(summary = "Modifier mon nom ; email, téléphone et catégorie via le secrétariat")
  public MeView update(
      @AuthenticationPrincipal AuthenticatedUser me, @Valid @RequestBody UpdateMeInput in) {
    return view(profiles.rename(me.id(), in.expectedVersion(), in.firstName(), in.lastName()));
  }

  private static MeView view(MyProfile p) {
    var a = p.account();
    return new MeView(
        a.id(),
        a.role(),
        a.firstName(),
        a.lastName(),
        a.email(),
        a.phone(),
        a.version(),
        p.student()
            .map(
                s ->
                    new MeView.StudentPart(
                        s.licenseCategory(), s.status(), s.referentInstructorId()))
            .orElse(null),
        p.hasPhoto() ? ProfilePhotoController.pathOf(a.id()) : null);
  }
}
