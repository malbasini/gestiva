package com.gestiva.accounting.v2.account.service;

import com.gestiva.accounting.v2.account.entity.Account;
import com.gestiva.accounting.v2.account.repository.AccountRepository;
import com.gestiva.common.exception.BusinessException;
import com.gestiva.platform.company.entity.Company;
import com.gestiva.platform.company.repository.CompanyRepository;
import com.gestiva.security.company.context.CompanyContext;
import com.gestiva.security.usercontext.TenantContext;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.core.authority.SimpleGrantedAuthority;

import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;
import static org.mockito.ArgumentMatchers.*;

@ExtendWith(MockitoExtension.class)
class AccountCreationServiceTest {
    @Mock AccountRepository accounts;
    @Mock CompanyRepository companies;
    @Mock CompanyContext companyContext;
    @Mock(answer = org.mockito.Answers.RETURNS_DEEP_STUBS) TenantContext tenantContext;
    AccountCreationService service;

    @BeforeEach void setup() {
        service = new AccountCreationService(accounts, companies, tenantContext, companyContext);
    }
    void auth(String role) {
        var user = tenantContext.getCurrentUserOrNull();
        when(user.getUserId()).thenReturn(10L);
        doReturn(List.of(new SimpleGrantedAuthority(role))).when(user).getAuthorities();
    }
    void admin() {
        auth("ROLE_ADMIN");
        when(tenantContext.getCurrentTenantId()).thenReturn(3L);
        when(companyContext.resolveCurrentCompanyId()).thenReturn(4L);
    }
    void locked() {
        Company c = mock(Company.class);
        when(c.isActive()).thenReturn(true);
        when(companies.findByTenantIdAndIdForUpdate(3L, 4L)).thenReturn(Optional.of(c));
    }
    AccountCreationService.Input input(String scope, String code, String type, String nature, String kind, String parent) {
        return new AccountCreationService.Input(scope, code, "Conto di prova", "", type, nature, kind, parent);
    }
    Account group(String type, int level, Long parentId) {
        Account a = new Account();
        a.setActive(true); a.setLeafAccount(false); a.setAccountType(type); a.setLevelNo(level); a.setParentId(parentId);
        return a;
    }
    @Test void createsScopedCreditNatureAssetLeaf() {
        admin(); locked();
        when(accounts.findByTenantIdAndCompanyIdAndId(3L, 4L, 100L)).thenReturn(Optional.of(group("ASSET",1,null)));
        assertEquals("1591",service.create(input("3:4","1591","ASSET","CREDIT","LEAF","100")));
        var cap = ArgumentCaptor.forClass(Account.class);
        verify(accounts).saveAndFlush(cap.capture());
        var a = cap.getValue();
        assertAll(() -> assertEquals(3L,a.getTenantId()), () -> assertEquals(4L,a.getCompanyId()),
                () -> assertEquals(100L,a.getParentId()), () -> assertEquals(2,a.getLevelNo()),
                () -> assertEquals("CREDIT",a.getNature()), () -> assertTrue(a.isActive()),
                () -> assertTrue(a.isLeafAccount()), () -> assertFalse(a.isSystemAccount()));
        var order = inOrder(companies, accounts);
        order.verify(companies).findByTenantIdAndIdForUpdate(3L,4L);
        order.verify(accounts).existsByTenantIdAndCompanyIdAndCode(3L,4L,"1591");
    }
    @Test void createsRootGroupWithNormalizedCode() {
        admin(); locked();
        assertEquals("EQ-01", service.create(input("3:4"," eq-01 ","EQUITY","CREDIT","GROUP","")));
        var cap = ArgumentCaptor.forClass(Account.class);
        verify(accounts).saveAndFlush(cap.capture());
        assertEquals(1,cap.getValue().getLevelNo());
        assertFalse(cap.getValue().isLeafAccount()); assertNull(cap.getValue().getParentId());
    }
    @Test void deniesAccountingUser() {
        auth("ROLE_ACCOUNTING");
        assertThrows(AccessDeniedException.class, () -> service.create(input("3:4","1591","ASSET","CREDIT","LEAF","100")));
        verifyNoInteractions(accounts, companies);
    }
    @Test void rejectsStaleScope() {
        admin();
        assertThrows(BusinessException.class, () -> service.create(input("3:5","1591","ASSET","CREDIT","LEAF","100")));
        verifyNoInteractions(accounts, companies);
    }
    @Test void rejectsReservedCode() {
        admin();
        assertThrows(BusinessException.class, () -> service.create(input("3:4","1500","ASSET","DEBIT","LEAF","100")));
        verifyNoInteractions(accounts, companies);
    }
    @Test void rejectsDuplicateInCurrentCompany() {
        admin(); locked();
        when(accounts.existsByTenantIdAndCompanyIdAndCode(3L,4L,"1591")).thenReturn(true);
        assertThrows(BusinessException.class, () -> service.create(input("3:4","1591","ASSET","CREDIT","LEAF","100")));
        verify(accounts,never()).saveAndFlush(any());
    }
    @Test void rejectsUnscopedParent() {
        admin(); locked();
        when(accounts.findByTenantIdAndCompanyIdAndId(3L,4L,999L)).thenReturn(Optional.empty());
        assertThrows(BusinessException.class, () -> service.create(input("3:4","1591","ASSET","CREDIT","LEAF","999")));
        verify(accounts,never()).saveAndFlush(any());
    }
    @Test void rejectsLeafParent() {
        admin(); locked();
        Account a = group("ASSET",1,null); a.setLeafAccount(true);
        when(accounts.findByTenantIdAndCompanyIdAndId(3L,4L,100L)).thenReturn(Optional.of(a));
        assertThrows(BusinessException.class, () -> service.create(input("3:4","1591","ASSET","CREDIT","LEAF","100")));
        verify(accounts,never()).saveAndFlush(any());
    }
    @Test void rejectsIncompatibleType() {
        admin(); locked();
        when(accounts.findByTenantIdAndCompanyIdAndId(3L,4L,100L)).thenReturn(Optional.of(group("COST",1,null)));
        assertThrows(BusinessException.class, () -> service.create(input("3:4","1591","ASSET","CREDIT","LEAF","100")));
        verify(accounts,never()).saveAndFlush(any());
    }
    @Test void rejectsInactiveAncestor() {
        admin(); locked();
        Account a = group("ASSET",1,null); a.setActive(false);
        when(accounts.findByTenantIdAndCompanyIdAndId(3L,4L,101L)).thenReturn(Optional.of(group("ASSET",2,100L)));
        when(accounts.findByTenantIdAndCompanyIdAndId(3L,4L,100L)).thenReturn(Optional.of(a));
        assertThrows(BusinessException.class, () -> service.create(input("3:4","1591","ASSET","CREDIT","LEAF","101")));
        verify(accounts,never()).saveAndFlush(any());
    }
    @Test void rejectsCycle() {
        admin(); locked();
        when(accounts.findByTenantIdAndCompanyIdAndId(3L,4L,100L)).thenReturn(Optional.of(group("ASSET",2,100L)));
        assertThrows(BusinessException.class, () -> service.create(input("3:4","1591","ASSET","CREDIT","LEAF","100")));
        verify(accounts,never()).saveAndFlush(any());
    }
    @Test void rejectsRootLeafAndInvalidCode() {
        admin();
        assertThrows(BusinessException.class, () -> service.create(input("3:4","1591","ASSET","CREDIT","LEAF","")));
        assertThrows(BusinessException.class, () -> service.create(input("3:4","bad code","ASSET","CREDIT","GROUP","")));
        verifyNoInteractions(accounts, companies);
    }
}
