package com.addon.eventplatform.organization;

import com.addon.eventplatform.event.ApiModels;
import javax.servlet.http.HttpServletRequest;
import javax.servlet.http.HttpServletResponse;
import javax.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContext;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.web.context.HttpSessionSecurityContextRepository;
import org.springframework.security.web.context.SecurityContextRepository;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.web.csrf.CsrfToken;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.server.ResponseStatusException;

@RestController
@RequestMapping("/api/auth")
public class AuthController {
    private final OrganizationRepository organizations;
    private final PasswordEncoder passwordEncoder;
    private final AuthenticationManager authenticationManager;
    private final SecurityContextRepository securityContextRepository =
        new HttpSessionSecurityContextRepository();

    public AuthController(OrganizationRepository organizations, PasswordEncoder passwordEncoder,
                          AuthenticationManager authenticationManager) {
        this.organizations = organizations;
        this.passwordEncoder = passwordEncoder;
        this.authenticationManager = authenticationManager;
    }

    /**
     * Returns the CSRF token that the browser must echo on state-changing requests.
     * This endpoint initializes the cookie/header pair used to protect registration and login.
     */
    @GetMapping("/csrf")
    public String csrf(CsrfToken csrfToken) {
        return csrfToken.getToken();
    }

    /**
     * Creates an organization account after validating its request.
     * The password is BCrypt-encoded before storage, and duplicate email addresses return 409.
     */
    @PostMapping("/register")
    public ApiModels.OrganizationView register(@Valid @RequestBody ApiModels.OrganizationRequest request) {
        String email = request.email.trim().toLowerCase();
        if (organizations.existsByEmailIgnoreCase(email)) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "An account with this email already exists");
        }
        Organization organization = organizations.save(new Organization(
            request.name.trim(), email, request.phone, passwordEncoder.encode(request.password),
            request.logoUrl, request.description));
        return view(organization);
    }

    /**
     * Verifies organization credentials and stores the authenticated identity in a new session.
     * Rotating the session ID prevents session fixation; the response contains only the profile DTO.
     */
    @PostMapping("/login")
    public ApiModels.OrganizationView login(@Valid @RequestBody ApiModels.LoginRequest request,
                                             HttpServletRequest servletRequest,
                                             HttpServletResponse servletResponse) {
        Authentication authentication = authenticationManager.authenticate(
            new UsernamePasswordAuthenticationToken(request.email.trim().toLowerCase(), request.password));
        servletRequest.getSession(true);
        servletRequest.changeSessionId();
        SecurityContext context = SecurityContextHolder.createEmptyContext();
        context.setAuthentication(authentication);
        SecurityContextHolder.setContext(context);
        securityContextRepository.saveContext(context, servletRequest, servletResponse);
        return view(organizations.findByEmailIgnoreCase(authentication.getName())
            .orElseThrow(() -> new ResponseStatusException(HttpStatus.UNAUTHORIZED)));
    }

    /**
     * Clears the security context and invalidates the current session.
     * The 204 response confirms sign-out without returning profile or session details.
     */
    @PostMapping("/logout")
    public void logout(HttpServletRequest request, HttpServletResponse response) {
        SecurityContextHolder.clearContext();
        if (request.getSession(false) != null) {
            request.getSession(false).invalidate();
        }
        response.setStatus(HttpStatus.NO_CONTENT.value());
    }

    /**
     * Returns the profile associated with the current session.
     * This lets the frontend restore the signed-in state after a page reload.
     */
    @GetMapping("/me")
    public ApiModels.OrganizationView me(@AuthenticationPrincipal OrganizationPrincipal principal) {
        return view(organizations.findById(principal.getOrganizationId())
            .orElseThrow(() -> new ResponseStatusException(HttpStatus.UNAUTHORIZED)));
    }

    /** Maps an organization entity to a response that never includes its password hash. */
    private ApiModels.OrganizationView view(Organization organization) {
        ApiModels.OrganizationView result = new ApiModels.OrganizationView();
        result.id = organization.getId();
        result.name = organization.getName();
        result.email = organization.getEmail();
        result.phone = organization.getPhone();
        result.logoUrl = organization.getLogoUrl();
        result.description = organization.getDescription();
        return result;
    }
}
