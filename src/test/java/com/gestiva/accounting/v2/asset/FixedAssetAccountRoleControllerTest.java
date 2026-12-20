package com.gestiva.accounting.v2.asset;

import com.gestiva.accounting.v2.asset.FixedAssetCategoryService.AccountRole;
import com.gestiva.common.exception.BusinessException;
import com.gestiva.security.company.context.CompanyContext;
import com.gestiva.security.usercontext.TenantContext;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;

import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.ui.ExtendedModelMap;
import org.springframework.web.servlet.mvc.support.RedirectAttributesModelMap;

import java.util.List;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class FixedAssetAccountRoleControllerTest {

    private static final AccountRole ROLE = AccountRole.ASSET;

    private static final String REDIRECT =
            "redirect:/v2/accounts/fixed-assets/account-roles";

    @Mock
    private FixedAssetAccountRoleService roles;

    @Mock(answer = org.mockito.Answers.RETURNS_DEEP_STUBS)
    private TenantContext tenantContext;

    @Mock
    private CompanyContext companyContext;

    private FixedAssetAccountRoleController controller;

    @BeforeEach
    void setUp() {
        controller = new FixedAssetAccountRoleController(
                roles, tenantContext, companyContext);
    }

    private void authenticate(String authority) {

        var user = tenantContext.getCurrentUserOrNull();

        when(user.getUserId()).thenReturn(10L);

        doReturn(List.of(new SimpleGrantedAuthority(authority)))
                .when(user).getAuthorities();
    }

    private void administrator() {
        authenticate("ROLE_ADMIN");
    }

    private void companyScope() {
        when(tenantContext.getCurrentTenantId()).thenReturn(2L);
        when(companyContext.requireCurrentCompanyId()).thenReturn(3L);
    }

    @Test
    void preparesAdministrationPageForAdministrator() {

        administrator();
        companyScope();

        when(roles.configured(ROLE)).thenReturn(List.of());
        when(roles.candidates(ROLE)).thenReturn(List.of());

        var model = new ExtendedModelMap();

        assertEquals(
                "accounting/v2/fixed-asset-account-roles",
                controller.page(ROLE, model));

        assertEquals(ROLE, model.get("selectedRole"));

        assertEquals(
                "Immobilizzazioni",
                model.get("selectedRoleLabel"));

        assertEquals("2:3", model.get("scope"));
        assertEquals(List.of(), model.get("configured"));
        assertEquals(List.of(), model.get("candidates"));

        verify(roles).configured(ROLE);
        verify(roles).candidates(ROLE);
    }

    @Test
    void rejectsNonAdministratorPage() {

        authenticate("ROLE_ACCOUNTING");

        assertThrows(AccessDeniedException.class,
                () -> controller.page(
                        ROLE, new ExtendedModelMap()));

        verifyNoInteractions(roles);
    }

    @Test
    void rejectsNonAdministratorMutations() {

        authenticate("ROLE_ACCOUNTING");

        assertThrows(AccessDeniedException.class,
                () -> controller.enable(
                        ROLE, 101L, "2:3",
                        new RedirectAttributesModelMap()));

        assertThrows(AccessDeniedException.class,
                () -> controller.disable(
                        ROLE, 101L, "2:3",
                        new RedirectAttributesModelMap()));

        verifyNoInteractions(roles);
    }

    @Test
    void rejectsAnonymousUser() {

        when(tenantContext.getCurrentUserOrNull())
                .thenReturn(null);

        assertThrows(AccessDeniedException.class,
                () -> controller.page(
                        ROLE, new ExtendedModelMap()));

        verifyNoInteractions(roles);
    }

    @Test
    void rejectsEnableAfterCompanySwitch() {

        administrator();
        companyScope();

        var redirect = new RedirectAttributesModelMap();

        assertEquals(REDIRECT,
                controller.enable(
                        ROLE, 101L, "2:4", redirect));

        assertTrue(
                redirect.getFlashAttributes().containsKey("error"));

        assertFalse(
                redirect.getFlashAttributes().containsKey("success"));

        verifyNoInteractions(roles);
    }

    @Test
    void rejectsDisableAfterTenantSwitch() {

        administrator();
        companyScope();

        var redirect = new RedirectAttributesModelMap();

        assertEquals(REDIRECT,
                controller.disable(
                        ROLE, 101L, "9:3", redirect));

        assertTrue(
                redirect.getFlashAttributes().containsKey("error"));

        verifyNoInteractions(roles);
    }

    @Test
    void enablesAuthorizedAccount() {

        administrator();
        companyScope();

        var redirect = new RedirectAttributesModelMap();

        assertEquals(REDIRECT,
                controller.enable(
                        ROLE, 101L, "2:3", redirect));

        verify(roles).enable(ROLE, 101L);

        assertEquals("ASSET", redirect.getAttribute("role"));

        assertTrue(
                redirect.getFlashAttributes().containsKey("success"));
    }

    @Test
    void disablesAuthorizedAccount() {

        administrator();
        companyScope();

        var redirect = new RedirectAttributesModelMap();

        assertEquals(REDIRECT,
                controller.disable(
                        ROLE, 101L, "2:3", redirect));

        verify(roles).disable(ROLE, 101L);

        assertTrue(
                redirect.getFlashAttributes().containsKey("success"));
    }

    @Test
    void exposesBusinessFailureWithoutSuccessMessage() {

        administrator();
        companyScope();

        doThrow(new BusinessException("Conto utilizzato"))
                .when(roles).disable(ROLE, 101L);

        var redirect = new RedirectAttributesModelMap();

        assertEquals(REDIRECT,
                controller.disable(
                        ROLE, 101L, "2:3", redirect));

        assertEquals(
                "Conto utilizzato",
                redirect.getFlashAttributes().get("error"));

        assertFalse(
                redirect.getFlashAttributes().containsKey("success"));
    }
}
