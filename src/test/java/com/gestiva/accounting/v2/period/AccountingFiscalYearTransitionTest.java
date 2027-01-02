package com.gestiva.accounting.v2.period;

import com.gestiva.common.exception.BusinessException;
import com.gestiva.security.company.context.CompanyContext;
import com.gestiva.security.usercontext.TenantContext;
import java.sql.ResultSet;
import java.time.LocalDate;
import java.time.YearMonth;
import java.util.List;
import java.util.stream.IntStream;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.core.RowMapper;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.transaction.annotation.Transactional;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;
import static org.mockito.ArgumentMatchers.*;

class AccountingFiscalYearTransitionTest {
    private final JdbcTemplate jdbc=mock(JdbcTemplate.class);
    private final TenantContext tenants=mock(TenantContext.class,RETURNS_DEEP_STUBS);
    private final CompanyContext companies=mock(CompanyContext.class);
    private final AccountingFiscalYearService years=new AccountingFiscalYearService(jdbc,tenants,companies);
    private final AccountingPeriodService periods=new AccountingPeriodService(jdbc,tenants,companies);
    private static final String ACTOR="synthetic@example.invalid", REASON="Verifica annuale";
    private static final LocalDate FIRST=LocalDate.of(2026,1,1), LAST=LocalDate.of(2026,12,31);
    private static final List<LocalDate> MONTHS=IntStream.rangeClosed(1,12).mapToObj(m->LocalDate.of(2026,m,1)).toList();

    @BeforeEach void scope(){
        when(tenants.getCurrentTenantId()).thenReturn(2L);
        when(companies.requireCurrentCompanyId()).thenReturn(4L);
        var u=tenants.getCurrentUserOrNull();
        when(u.getUserId()).thenReturn(10L);
        when(u.getTenantId()).thenReturn(2L);
        when(u.getEmail()).thenReturn(ACTOR);
        doReturn(List.of(new SimpleGrantedAuthority("ROLE_ADMIN"))).when(u).getAuthorities();
    }
    private void lock(){
        when(jdbc.queryForList(contains("FOR UPDATE"),eq(Long.class),eq(2L),eq(4L))).thenReturn(List.of(4L));
    }
    private void state(String value,long version) throws Exception {
        var rs=mock(ResultSet.class);
        when(rs.getString("state")).thenReturn(value);when(rs.getLong("state_version")).thenReturn(version);
        when(jdbc.query(contains("SELECT state, state_version"),org.mockito.ArgumentMatchers.<RowMapper<Object>>any(),
                eq(2L),eq(4L),eq(2026))).thenAnswer(inv->{
            RowMapper<Object> mapper=inv.getArgument(1);
            return List.of(mapper.mapRow(rs,0));
        });
    }
    private void months(List<LocalDate> list){
        when(jdbc.query(contains("ORDER BY month_start FOR SHARE"),org.mockito.ArgumentMatchers.<RowMapper<LocalDate>>any(),
                eq(2L),eq(4L),eq(FIRST),eq(LAST))).thenReturn(list);
    }
    private void write(String from,String to,long v,int update,int event){
        when(jdbc.update(contains("UPDATE accounting_fiscal_year SET"),eq(to),eq(v+1),
                eq(2L),eq(4L),eq(2026),eq(from),eq(v))).thenReturn(update);
        when(jdbc.update(contains("INSERT INTO accounting_fiscal_year_event"),eq(2L),eq(4L),eq(2026),
                eq("CLOSED".equals(to)?"CLOSED":"REOPENED"),eq(from),eq(to),eq(v+1),
                eq(10L),eq(ACTOR),eq(REASON))).thenReturn(event);
    }
    private boolean change(boolean close,long version){
        return years.changeStateForScope(2026,close,version,REASON,2L,4L);
    }
    private void noWrites(){
        verify(jdbc,never()).update(anyString(),any(Object[].class));
    }

    @Test void closesOnlyWithAllTwelveMonthsAndAuditUnderCompanyLock() throws Exception {
        lock();state("OPEN",0);months(MONTHS);write("OPEN","CLOSED",0,1,1);
        assertTrue(change(true,0));
        var order=inOrder(jdbc);
        order.verify(jdbc).queryForList(argThat(s->s.contains("FROM company")&&s.contains("FOR UPDATE")),eq(Long.class),eq(2L),eq(4L));
        order.verify(jdbc).query(argThat(s->s.contains("accounting_fiscal_year")&&s.contains("FOR UPDATE")),org.mockito.ArgumentMatchers.<RowMapper<Object>>any(),eq(2L),eq(4L),eq(2026));
        order.verify(jdbc).query(contains("ORDER BY month_start FOR SHARE"),org.mockito.ArgumentMatchers.<RowMapper<LocalDate>>any(),eq(2L),eq(4L),eq(FIRST),eq(LAST));
        order.verify(jdbc).update(contains("UPDATE accounting_fiscal_year SET"),eq("CLOSED"),eq(1L),eq(2L),eq(4L),eq(2026),eq("OPEN"),eq(0L));
        order.verify(jdbc).update(contains("INSERT INTO accounting_fiscal_year_event"),eq(2L),eq(4L),eq(2026),eq("CLOSED"),eq("OPEN"),eq("CLOSED"),eq(1L),eq(10L),eq(ACTOR),eq(REASON));
        verifyNoMoreInteractions(jdbc);
    }
    @Test void incompleteMonthsCannotClose() throws Exception {
        lock();state("OPEN",0);months(MONTHS.subList(0,11));
        assertThrows(BusinessException.class,()->change(true,0));noWrites();
    }
    @Test void duplicateMonthsCannotClose() throws Exception {
        lock();state("OPEN",0);var wrong=new java.util.ArrayList<>(MONTHS);wrong.set(11,FIRST);months(wrong);
        assertThrows(BusinessException.class,()->change(true,0));noWrites();
    }
    @Test void reopeningNeverChangesMonths() throws Exception {
        lock();state("CLOSED",1);write("CLOSED","OPEN",1,1,1);
        assertTrue(change(false,1));
        verify(jdbc).update(contains("UPDATE accounting_fiscal_year SET"),eq("OPEN"),eq(2L),eq(2L),eq(4L),eq(2026),eq("CLOSED"),eq(1L));
        verify(jdbc).update(contains("INSERT INTO accounting_fiscal_year_event"),eq(2L),eq(4L),eq(2026),eq("REOPENED"),eq("CLOSED"),eq("OPEN"),eq(2L),eq(10L),eq(ACTOR),eq(REASON));
        verify(jdbc,never()).query(contains("FROM accounting_period"),org.mockito.ArgumentMatchers.<RowMapper<LocalDate>>any(),eq(2L),eq(4L),eq(FIRST),eq(LAST));
    }
    @Test void immediateRepeatedCloseIsIdempotent() throws Exception {
        lock();state("CLOSED",1);assertFalse(change(true,0));assertFalse(change(true,1));noWrites();
    }
    @Test void staleCloseCannotUndoReopening() throws Exception {
        lock();state("OPEN",2);assertThrows(BusinessException.class,()->change(true,0));noWrites();
    }
    @Test void oldDuplicateAfterSeveralTransitionsIsRejected() throws Exception {
        lock();state("CLOSED",3);assertThrows(BusinessException.class,()->change(true,0));noWrites();
    }
    @Test void unconfiguredYearCannotTransition() {
        lock();assertThrows(BusinessException.class,()->change(true,0));noWrites();
    }
    @Test void invalidVersionYearOrReasonRejectedBeforeSql(){
        assertThrows(BusinessException.class,()->change(true,-1));
        assertThrows(BusinessException.class,()->years.changeStateForScope(999,true,0,REASON,2L,4L));
        assertThrows(BusinessException.class,()->years.changeStateForScope(2026,true,0," ",2L,4L));
        assertThrows(BusinessException.class,()->years.changeStateForScope(2026,true,0,"x".repeat(501),2L,4L));
        verifyNoInteractions(jdbc);
    }
    @Test void staleCompanyOrTenantRejectedBeforeSql(){
        assertThrows(BusinessException.class,()->years.changeStateForScope(2026,true,0,REASON,2L,5L));
        assertThrows(BusinessException.class,()->years.changeStateForScope(2026,true,0,REASON,3L,4L));
        verifyNoInteractions(jdbc);
    }
    @Test void nonAdminCannotTransition(){
        var u=tenants.getCurrentUserOrNull();
        doReturn(List.of(new SimpleGrantedAuthority("ROLE_ACCOUNTING"))).when(u).getAuthorities();
        assertThrows(AccessDeniedException.class,()->change(true,0));verifyNoInteractions(jdbc);
    }
    @Test void invalidActorCannotTransition(){
        var u=tenants.getCurrentUserOrNull();when(u.getEmail()).thenReturn(" ");
        assertThrows(BusinessException.class,()->change(true,0));verifyNoInteractions(jdbc);
    }
    @Test void missingCompanyCannotTransition(){
        assertThrows(BusinessException.class,()->change(true,0));noWrites();
    }
    @Test void failedUpdateDoesNotInsertEvent() throws Exception {
        lock();state("OPEN",0);months(MONTHS);write("OPEN","CLOSED",0,0,0);
        assertThrows(BusinessException.class,()->change(true,0));
        verify(jdbc,never()).update(contains("INSERT INTO accounting_fiscal_year_event"),any(Object[].class));
    }
    @Test void failedAuditPropagatesForTransactionRollback() throws Exception {
        lock();state("OPEN",0);months(MONTHS);write("OPEN","CLOSED",0,1,0);
        assertThrows(BusinessException.class,()->change(true,0));
    }
    @Test void monthlyReopeningBlockedByClosedYearUnderCompanyLock(){
        lock();
        when(jdbc.queryForList(contains("accounting_fiscal_year"),eq(String.class),eq(2L),eq(4L),eq(2026))).thenReturn(List.of("CLOSED"));
        assertThrows(BusinessException.class,()->periods.changeState(YearMonth.of(2026,1),false,REASON));
        var order=inOrder(jdbc);
        order.verify(jdbc).queryForList(contains("FOR UPDATE"),eq(Long.class),eq(2L),eq(4L));
        order.verify(jdbc).queryForList(contains("FOR SHARE"),eq(String.class),eq(2L),eq(4L),eq(2026));
        verifyNoMoreInteractions(jdbc);
    }
    @Test void transactionalBoundaryAndMonthCalendar(){
        assertFalse(assertDoesNotThrow(()->AccountingFiscalYearService.class.getMethod("changeStateForScope",
                int.class,boolean.class,long.class,String.class,Long.class,Long.class)).getAnnotation(Transactional.class).readOnly());
        var all=MONTHS.stream().map(m->new AccountingPeriodService.Period(YearMonth.from(m),true)).toList();
        assertTrue(new AccountingPeriodService.Calendar(2026,all,List.of()).allClosed());
        assertFalse(new AccountingPeriodService.Calendar(2026,all.subList(0,11),List.of()).allClosed());
    }
}
