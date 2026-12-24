package com.gestiva.accounting.v2.asset.sale;

import com.gestiva.accounting.v2.asset.sale.FixedAssetSaleReversalPreparationService.*;
import com.gestiva.common.exception.BusinessException;
import java.lang.reflect.Proxy;
import java.math.BigDecimal;
import java.sql.*;
import java.time.LocalDate;
import java.util.*;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.core.PreparedStatementCreator;
import org.springframework.jdbc.core.RowMapper;
import org.springframework.jdbc.support.KeyHolder;
import org.springframework.transaction.support.TransactionSynchronizationManager;
import static org.junit.jupiter.api.Assertions.*;

class FixedAssetSaleReversalServiceTest {
    private static BigDecimal b(String s){return new BigDecimal(s);}

    static final LocalDate DATE=LocalDate.of(2026,12,20);
    static FixedAssetSaleReversalRequest req(){return new FixedAssetSaleReversalRequest(30,DATE.plusDays(1),"Storno");}
    static Prepared prepared(String net,String pct,String fund){
        var r=new FixedAssetSaleRequest(401,1,DATE,b(net),b(pct),"Sale","KEY-1");
        var a=new FixedAssetSalePostingPlan.Accounts(1101,1102,1103,1104,1106,1107,1108);
        var original=FixedAssetSalePostingPlan.calculate(r,b("1000"),b(fund),a);
        var total=original.amounts().invoiceTotal();
        var due=new FixedAssetSaleReversalPlan.Due("OPEN",total,b("0"),b("0"),total,0,0);
        var plan=FixedAssetSaleReversalPlan.calculate(req(),r,original.amounts(),a,original.invoiceLines(),original.saleLines(),due);
        return new Prepared(1,11,req(),401,51,52,1,53,54,"F-00010","Synthetic sale",plan);
    }
    static Prepared standard(){return prepared("950.03","22","100");}
    private static void tx(){
        TransactionSynchronizationManager.setActualTransactionActive(true);
        TransactionSynchronizationManager.setCurrentTransactionIsolationLevel(Connection.TRANSACTION_READ_COMMITTED);
    }
    @AfterEach void clear(){
        TransactionSynchronizationManager.setActualTransactionActive(false);
        TransactionSynchronizationManager.setCurrentTransactionIsolationLevel(null);
        TransactionSynchronizationManager.setCurrentTransactionReadOnly(false);
    }
    private record Call(String sql,List<Object> args) {}
    private static class FakeJdbc extends JdbcTemplate {
        final List<Call> writes=new ArrayList<>();
        long seq=10, nextKey=1000;
        boolean existing, missingSequence, badWrite;
        String failOn="";
        @SuppressWarnings("unchecked")
        static <T> T proxy(Class<T> type,java.lang.reflect.InvocationHandler h){
            return (T)Proxy.newProxyInstance(type.getClassLoader(),new Class<?>[]{type},h);
        }
        @Override public <T> List<T> query(String sql,RowMapper<T> mapper,Object... args){
            if(missingSequence)return List.of();
            boolean inv="CUSTOMER_CREDIT_NOTE".equals(args[2]);
            ResultSet rs=proxy(ResultSet.class,(p,m,a)->switch(m.getName()){
                case "getLong" -> ((Integer)a[0])==1?(inv?1L:2L):seq;
                case "getInt" -> 5;
                case "getString" -> inv?"NC-":"JE-";
                default -> throw new UnsupportedOperationException(m.getName());
            });
            try{return List.of(mapper.mapRow(rs,0));}catch(SQLException e){throw new AssertionError(e);}
        }
        @Override public <T> List<T> queryForList(String sql,Class<T> type,Object... args){
            return existing?List.of(type.cast(88L)):List.of();
        }
        @Override public int update(String sql,Object... args){
            writes.add(new Call(sql,List.of(args)));
            if(!failOn.isEmpty()&&sql.contains(failOn))throw new IllegalStateException("Injected failure");
            return badWrite?0:1;
        }
        @Override public int update(PreparedStatementCreator creator,KeyHolder key){
            var args=new ArrayList<Object>();var query=new String[1];
            PreparedStatement ps=proxy(PreparedStatement.class,(p,m,a)->{
                if(m.getName().equals("setObject")){assertEquals(args.size()+1,a[0]);args.add(a[1]);return null;}
                throw new UnsupportedOperationException(m.getName());
            });
            Connection conn=proxy(Connection.class,(p,m,a)->{
                if(m.getName().equals("prepareStatement")){query[0]=(String)a[0];assertEquals(Statement.RETURN_GENERATED_KEYS,a[1]);return ps;}
                throw new UnsupportedOperationException(m.getName());
            });
            try{creator.createPreparedStatement(conn);}catch(SQLException e){throw new AssertionError(e);}
            assertEquals(query[0].chars().filter(c->c=='?').count(),args.size());
            writes.add(new Call(query[0],List.copyOf(args)));
            if(!failOn.isEmpty()&&query[0].contains(failOn))throw new IllegalStateException("Injected failure");
            key.getKeyList().add(Map.of("ID",nextKey++));return 1;
        }
        Call first(String contains){return writes.stream().filter(x->x.sql.contains(contains)).findFirst().orElseThrow();}
        long count(String contains){return writes.stream().filter(x->x.sql.contains(contains)).count();}
    }

    static FixedAssetSaleReversalPreparationService prep(Outcome o){
        return new FixedAssetSaleReversalPreparationService(null,null,null,null){
            @Override public Outcome prepare(FixedAssetSaleReversalRequest r){return o;}
        };
    }
    @Test void newReversalWrites() {
        var jdbc=new FakeJdbc();tx();
        var result=new FixedAssetSaleReversalService(prep(standard()),new FixedAssetSaleReversalWriter(jdbc)).reverse(req());
        assertFalse(result.replayed());assertEquals(30,result.saleId());
        assertEquals(1000,result.creditNoteId());assertEquals(1002,result.creditNoteEntryId());assertEquals(1003,result.reversalEntryId());
    }
    @Test void replayNoWrites() {
        var jdbc=new FakeJdbc();
        var result=new FixedAssetSaleReversalService(prep(new Replay(30,91,92,93)),new FixedAssetSaleReversalWriter(jdbc)).reverse(req());
        assertTrue(result.replayed());assertEquals(91,result.creditNoteId());assertEquals(93,result.reversalEntryId());
        assertTrue(jdbc.writes.isEmpty());
    }
    @Test void documentAndNetGross() {
        var jdbc=new FakeJdbc();tx();new FixedAssetSaleReversalWriter(jdbc).post(standard());
        assertEquals(List.of(11L,1L,11L,1L,10L),jdbc.writes.get(0).args);
        assertEquals(List.of(12L,1L,11L,2L,10L),jdbc.writes.get(1).args);
        assertEquals(List.of(1L,11L,"NC-00010",DATE.plusDays(1),51L,1L,"Storno",b("950.03"),b("209.01"),b("1159.04")),jdbc.first("INSERT INTO credit_note (").args);
        assertEquals(List.of(1L,11L,1000L,52L,"Synthetic sale",b("950.03"),b("22.00"),b("950.03"),b("209.01"),b("1159.04")),jdbc.first("INSERT INTO credit_note_line").args);
        assertEquals(2,jdbc.count("INSERT INTO journal_entry ("));
        assertEquals(7,jdbc.count("INSERT INTO journal_entry_line"));
    }
    @Test void fullSettlementNoCash() {
        var jdbc=new FakeJdbc();tx();new FixedAssetSaleReversalWriter(jdbc).post(standard());
        assertEquals(List.of(1L,11L,1000L,b("1159.04"),b("1159.04"),b("0.00"),"SETTLED"),jdbc.first("INSERT INTO credit_note_financial_position").args);
        assertEquals(List.of(1L,11L,1004L,53L,"FA-SALE-REVERSAL:30",DATE.plusDays(1),b("1159.04"),"Storno cessione cespite 401 - fattura F-00010"),jdbc.first("INSERT INTO customer_credit_note_compensation").args);
        assertEquals(List.of(b("1159.04"),b("0.00"),"PAID",1L,11L,53L,51L,b("1159.04"),b("1159.04")),jdbc.first("UPDATE payment_due").args);
        assertEquals(0,jdbc.count("INSERT INTO payment_due_transaction"));
        assertEquals(0,jdbc.count("UPDATE invoice"));
        assertEquals(0,jdbc.count("inventory_"));
    }
    @Test void exactReversalAnchorAndFinalUpdate() {
        var jdbc=new FakeJdbc();tx();new FixedAssetSaleReversalWriter(jdbc).post(standard());
        assertEquals(List.of(54L,1003L,401L),jdbc.first("INSERT INTO fixed_asset_disposal_reversal").args);
        assertTrue(jdbc.writes.getLast().sql.contains("UPDATE fixed_asset_sale"));
        assertEquals(List.of(1000L,1002L,1003L,DATE.plusDays(1),"Storno",1L,11L,30L,401L,51L,54L,401L),jdbc.writes.getLast().args);
        assertEquals(0,jdbc.count("UPDATE fixed_asset_disposal "));
        assertEquals(0,jdbc.count("DELETE"));
    }
    @Test void zeroVatLoss() {
        var jdbc=new FakeJdbc();tx();new FixedAssetSaleReversalWriter(jdbc).post(prepared("500","0","0"));
        assertEquals(5,jdbc.count("INSERT INTO journal_entry_line"));
        assertTrue(jdbc.first("INSERT INTO credit_note_line").args.contains(b("0.00")));
    }
    @Test void noTransactionRejected() {
        var jdbc=new FakeJdbc();
        assertThrows(BusinessException.class,()->new FixedAssetSaleReversalWriter(jdbc).post(standard()));
        assertThrows(BusinessException.class,()->new FixedAssetSaleReversalPreparationService(jdbc,null,null,null).prepare(req()));
        assertTrue(jdbc.writes.isEmpty());
    }
    @Test void readOnlyRejected() {
        var jdbc=new FakeJdbc();tx();TransactionSynchronizationManager.setCurrentTransactionReadOnly(true);
        assertThrows(BusinessException.class,()->new FixedAssetSaleReversalWriter(jdbc).post(standard()));
        assertTrue(jdbc.writes.isEmpty());
    }
    @Test void wrongIsolationRejected() {
        var jdbc=new FakeJdbc();tx();TransactionSynchronizationManager.setCurrentTransactionIsolationLevel(Connection.TRANSACTION_REPEATABLE_READ);
        assertThrows(BusinessException.class,()->new FixedAssetSaleReversalWriter(jdbc).post(standard()));
        assertTrue(jdbc.writes.isEmpty());
    }
    @Test void missingSequenceNoWrites() {
        var jdbc=new FakeJdbc();jdbc.missingSequence=true;tx();
        assertThrows(BusinessException.class,()->new FixedAssetSaleReversalWriter(jdbc).post(standard()));
        assertTrue(jdbc.writes.isEmpty());
    }
    @Test void exhaustedSequenceNoWrites() {
        var jdbc=new FakeJdbc();jdbc.seq=Long.MAX_VALUE;tx();
        assertThrows(BusinessException.class,()->new FixedAssetSaleReversalWriter(jdbc).post(standard()));
        assertTrue(jdbc.writes.isEmpty());
    }
    @Test void lateCompensationFailureStops() {
        var jdbc=new FakeJdbc();jdbc.failOn="INSERT INTO customer_credit_note_compensation";tx();
        assertThrows(IllegalStateException.class,()->new FixedAssetSaleReversalWriter(jdbc).post(standard()));
        assertEquals(2,jdbc.count("INSERT INTO journal_entry ("));assertEquals(0,jdbc.count("UPDATE payment_due"));
        assertEquals(0,jdbc.count("UPDATE fixed_asset_sale"));
    }
    @Test void dueFailureStopsBeforeReopening() {
        var jdbc=new FakeJdbc();jdbc.failOn="UPDATE payment_due";tx();
        assertThrows(IllegalStateException.class,()->new FixedAssetSaleReversalWriter(jdbc).post(standard()));
        assertEquals(0,jdbc.count("INSERT INTO fixed_asset_disposal_reversal"));
        assertEquals(0,jdbc.count("UPDATE fixed_asset_sale"));
    }
    @Test void finalFailurePropagates() {
        var jdbc=new FakeJdbc();jdbc.failOn="UPDATE fixed_asset_sale";tx();
        assertThrows(IllegalStateException.class,()->new FixedAssetSaleReversalService(prep(standard()),new FixedAssetSaleReversalWriter(jdbc)).reverse(req()));
        assertTrue(jdbc.writes.getLast().sql.contains("UPDATE fixed_asset_sale"));
    }
    @Test void badAffectedRowsStops() {
        var jdbc=new FakeJdbc();jdbc.badWrite=true;tx();
        assertThrows(IllegalStateException.class,()->new FixedAssetSaleReversalWriter(jdbc).post(standard()));
        assertEquals(1,jdbc.writes.size());
    }
    @Test void nullRequestRejected() {
        var jdbc=new FakeJdbc();
        assertThrows(BusinessException.class,()->new FixedAssetSaleReversalService(prep(standard()),new FixedAssetSaleReversalWriter(jdbc)).reverse(null));
        assertTrue(jdbc.writes.isEmpty());
    }
}
