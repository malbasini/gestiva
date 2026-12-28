package com.gestiva.accounting.v2.report.core;

import com.gestiva.accounting.v2.account.entity.Account;
import com.gestiva.accounting.v2.account.repository.AccountRepository;
import com.gestiva.accounting.v2.journal.entity.JournalEntry;
import com.gestiva.accounting.v2.journal.entity.JournalEntryLine;
import com.gestiva.accounting.v2.journal.repository.JournalEntryRepository;
import com.gestiva.accounting.v2.journal.repository.JournalEntryLineRepository;
import com.gestiva.common.exception.BusinessException;
import com.gestiva.security.company.context.CompanyContext;
import com.gestiva.security.usercontext.TenantContext;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.junit.jupiter.api.extension.ExtendWith;
import org.springframework.transaction.annotation.Isolation;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class AccountLedgerReadServiceTest {
    private static final long TENANT = 2L, COMPANY = 3L;
    private static final LocalDate FROM = LocalDate.of(2026, 1, 1);
    private static final LocalDate TO = LocalDate.of(2026, 12, 31);
    @Mock JournalEntryRepository entries;
    @Mock JournalEntryLineRepository lines;
    @Mock AccountRepository accounts;
    @Mock TenantContext tenant;
    @Mock CompanyContext company;
    AccountLedgerReadService service;

    @BeforeEach void setup() {
        service = new AccountLedgerReadService(entries, lines, accounts, tenant, company);
    }
    void tenantOnly() { when(tenant.getCurrentTenantIdOrNull()).thenReturn(TENANT); }
    void context() {
        tenantOnly();
        when(company.resolveCurrentCompanyId()).thenReturn(COMPANY);
    }
    AccountLedgerReadService.LedgerResult build() { return service.build(TENANT, 1L, FROM, TO, "EUR"); }
    static BigDecimal money(String s) { return new BigDecimal(s); }
    Account account(long id, boolean active) {
        Account a = new Account();
        a.setId(id); a.setTenantId(TENANT); a.setCompanyId(COMPANY);
        a.setCode(id == 1 ? "1000" : "3000");
        a.setName(id == 1 ? "Banca" : "Capitale");
        a.setAccountType(id == 1 ? "ASSET" : "EQUITY");
        a.setNature(id == 1 ? "DEBIT" : "CREDIT");
        a.setLeafAccount(true); a.setActive(active);
        return a;
    }
    JournalEntry entry(long id, LocalDate date, String amount) {
        JournalEntry e = new JournalEntry();
        e.setId(id); e.setTenantId(TENANT); e.setCompanyId(COMPANY);
        e.setEntryNumber("JE-"+id); e.setCausalCode("MANUAL_JOURNAL"); e.setDescription("Test entry");
        e.setEntryDate(date); e.setCurrencyCode("EUR"); e.setPosted(true);
        e.setTotalDebit(money(amount)); e.setTotalCredit(money(amount));
        return e;
    }
    JournalEntryLine line(long id, long e, int n, long account, String d, String c) {
        JournalEntryLine l = new JournalEntryLine();
        l.setId(id); l.setTenantId(TENANT); l.setCompanyId(COMPANY);
        l.setJournalEntryId(e); l.setLineNo(n); l.setAccountId(account);
        l.setDescription("Riga "+id); l.setDebitAmount(money(d)); l.setCreditAmount(money(c));
        return l;
    }
    void fixture(List<Account> a, List<JournalEntry> e, List<JournalEntryLine> l) {
        when(accounts.findByTenantIdAndCompanyIdOrderByCodeAsc(TENANT, COMPANY)).thenReturn(a);
        when(entries.findByTenantIdAndCompanyIdAndPostedTrueAndEntryDateLessThanEqualOrderByEntryDateAscIdAsc(
                TENANT, COMPANY, TO)).thenReturn(e);
        when(lines.findPostedLinesThrough(TENANT, COMPANY, TO)).thenReturn(l);
    }
    void rejectedBeforeQueries() {
        verifyNoInteractions(accounts, entries, lines);
    }
    @Test void readOnlyConsistentTransactionContract() throws Exception {
        var annotation = AccountLedgerReadService.class.getMethod("build",
                Long.class, Long.class, LocalDate.class, LocalDate.class, String.class).getAnnotation(Transactional.class);
        assertNotNull(annotation);
        assertTrue(annotation.readOnly());
        assertEquals(Isolation.REPEATABLE_READ, annotation.isolation());
        assertEquals(Propagation.REQUIRES_NEW, annotation.propagation());
    }
    @Test void openingPeriodAndClosingUseScopedPostedHistory() {
        context();
        fixture(List.of(account(1,true),account(2,false)),
                List.of(entry(10,FROM.minusDays(1),"100.00"), entry(11,TO,"50.00")),
                List.of(line(101,10,1,1,"100.00","0.00"), line(102,10,2,2,"0.00","100.00"),
                        line(103,11,1,2,"50.00","0.00"), line(104,11,2,1,"0.00","50.00"),
                        line(105,11,3,1,"0.00","0.00")));
        var r = build();
        assertEquals(new TrialBalanceCalculator.Scope(TENANT,COMPANY),r.ledger().scope());
        assertEquals(money("100.00"),r.ledger().openingSigned());
        assertEquals(money("0.00"),r.ledger().movementDebit());
        assertEquals(money("50.00"),r.ledger().movementCredit());
        assertEquals(money("50.00"),r.ledger().closingSigned());
        assertEquals(1,r.details().size());
        var detail=r.details().getFirst();
        assertEquals(104L,detail.movement().lineId());
        assertEquals("JE-11",detail.entryNumber());
        assertEquals("MANUAL_JOURNAL",detail.causalCode());
        assertEquals("Riga 104",detail.description());
        assertEquals(money("50.00"),detail.movement().runningSigned());
        assertThrows(UnsupportedOperationException.class,()->r.details().clear());
        verify(lines).countUnlinkedScopedLines(TENANT, COMPANY);
        verify(lines).countForeignLinesForPostedEntriesThrough(TENANT, COMPANY, TO);
        verify(accounts).findByTenantIdAndCompanyIdOrderByCodeAsc(TENANT, COMPANY);
        verify(entries).findByTenantIdAndCompanyIdAndPostedTrueAndEntryDateLessThanEqualOrderByEntryDateAscIdAsc(TENANT,COMPANY,TO);
        verify(lines).findPostedLinesThrough(TENANT,COMPANY,TO);
        verifyNoMoreInteractions(accounts, entries, lines);
    }
    @Test void emptyLedger() {
        context();
        fixture(List.of(account(1,true)),List.of(),List.of());
        var r = build();
        assertTrue(r.details().isEmpty()); assertEquals(money("0.00"),r.ledger().closingSigned());
    }
    @Test void missingTenant() {
        assertThrows(BusinessException.class,this::build); rejectedBeforeQueries(); verifyNoInteractions(company);
    }
    @Test void mismatchedTenant() {
        tenantOnly();
        assertThrows(BusinessException.class,()->service.build(9L,1L,FROM,TO,"EUR"));
        rejectedBeforeQueries(); verifyNoInteractions(company);
    }
    @Test void missingCompany() {
        tenantOnly();
        assertThrows(BusinessException.class,this::build); rejectedBeforeQueries();
    }
    @Test void invalidDates() {
        tenantOnly();
        assertThrows(BusinessException.class,()->service.build(TENANT,1L,TO,FROM,"EUR"));
        assertThrows(BusinessException.class,()->service.build(TENANT,1L,LocalDate.of(999,1,1),TO,"EUR"));
        rejectedBeforeQueries(); verifyNoInteractions(company);
    }
    @Test void invalidCurrency() {
        tenantOnly();
        assertThrows(BusinessException.class,()->service.build(TENANT,1L,FROM,TO,"eur"));
        rejectedBeforeQueries(); verifyNoInteractions(company);
    }
    @Test void unlinkedScopedLineStopsRead() {
        context();
        when(lines.countUnlinkedScopedLines(TENANT,COMPANY)).thenReturn(1L);
        assertThrows(BusinessException.class,this::build);
        verifyNoInteractions(accounts,entries);
        verify(lines,never()).findPostedLinesThrough(TENANT,COMPANY,TO);
    }
    @Test void foreignLineStopsRead() {
        context();
        when(lines.countForeignLinesForPostedEntriesThrough(TENANT,COMPANY,TO)).thenReturn(1L);
        assertThrows(BusinessException.class,this::build);
        verifyNoInteractions(accounts,entries);
        verify(lines,never()).findPostedLinesThrough(TENANT,COMPANY,TO);
    }
    @Test void mismatchedAccountScopeFailsClosed() {
        context();
        var a = account(1,true); a.setCompanyId(9L);
        fixture(List.of(a),List.of(),List.of());
        assertThrows(BusinessException.class,this::build);
    }
    @Test void unpostedHeaderReturnedByRepositoryFailsClosed() {
        context();
        var e = entry(10,FROM,"100.00"); e.setPosted(false);
        fixture(List.of(),List.of(e),List.of());
        assertThrows(BusinessException.class,this::build);
    }
    @Test void futureHeaderReturnedByRepositoryFailsClosed() {
        context();
        fixture(List.of(),List.of(entry(10,TO.plusDays(1),"100.00")),List.of());
        assertThrows(BusinessException.class,this::build);
    }
    @Test void foreignCurrencyFailsClosed() {
        context();
        var e = entry(10,FROM,"100.00"); e.setCurrencyCode("USD");
        fixture(List.of(account(1,true),account(2,true)),List.of(e),
                List.of(line(101,10,1,1,"100.00","0.00"),line(102,10,2,2,"0.00","100.00")));
        assertThrows(BusinessException.class,this::build);
    }
    @Test void headerLineMismatchFailsClosed() {
        context();
        fixture(List.of(account(1,true),account(2,true)),List.of(entry(10,FROM,"100.00")),
                List.of(line(101,10,1,1,"90.00","0.00"),line(102,10,2,2,"0.00","90.00")));
        assertThrows(BusinessException.class,this::build);
    }
    @Test void mismatchedLineScopeFailsClosed() {
        context();
        var l = line(101,10,1,1,"100.00","0.00"); l.setTenantId(9L);
        fixture(List.of(account(1,true),account(2,true)),List.of(entry(10,FROM,"100.00")),
                List.of(l,line(102,10,2,2,"0.00","100.00")));
        assertThrows(BusinessException.class,this::build);
    }
    @Test void invalidAccountTypeFailsClosed() {
        context();
        var a = account(1,true); a.setAccountType("UNKNOWN");
        fixture(List.of(a),List.of(),List.of());
        assertThrows(BusinessException.class,this::build);
    }

    @Test void foreignOrUnknownSelectedAccountRejected() {
        context();
        fixture(List.of(account(1,true)),List.of(),List.of());
        assertThrows(BusinessException.class,()->service.build(TENANT,99L,FROM,TO,"EUR"));
    }
    @Test void invalidSelectedAccountBeforeQueries() {
        tenantOnly();
        assertThrows(BusinessException.class,()->service.build(TENANT,null,FROM,TO,"EUR"));
        assertThrows(BusinessException.class,()->service.build(TENANT,0L,FROM,TO,"EUR"));
        rejectedBeforeQueries(); verifyNoInteractions(company);
    }
    @Test void openingOnlyInactiveAccountPreserved() {
        context();
        fixture(List.of(account(1,false),account(2,true)),List.of(entry(10,FROM.minusDays(1),"20")),
                List.of(line(101,10,1,1,"20","0"),line(102,10,2,2,"0","20")));
        var r=build();
        assertFalse(r.ledger().account().active());
        assertEquals(money("20.00"),r.ledger().openingSigned());
        assertEquals(r.ledger().openingSigned(),r.ledger().closingSigned());
        assertTrue(r.details().isEmpty());
    }
    @Test void invalidMovementMetadataRejected() {
        context();
        var e=entry(10,FROM,"1"); e.setEntryNumber(null);
        fixture(List.of(account(1,true),account(2,true)),List.of(e),
                List.of(line(101,10,1,1,"1","0"),line(102,10,2,2,"0","1")));
        assertThrows(BusinessException.class,this::build);
    }
}
