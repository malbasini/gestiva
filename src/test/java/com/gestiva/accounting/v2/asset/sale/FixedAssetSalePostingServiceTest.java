package com.gestiva.accounting.v2.asset.sale;

import com.gestiva.accounting.v2.asset.sale.FixedAssetSalePreparationService.*;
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

class FixedAssetSalePostingServiceTest {
    private static BigDecimal b(String s){return new BigDecimal(s);}
    private static FixedAssetSaleRequest request(String date,String net,String tax) {
        return new FixedAssetSaleRequest(401,1,LocalDate.parse(date),b(net),b(tax),"Test","TEST-1");
    }
    private static Prepared prepared(FixedAssetSaleRequest r,String fund) {
        var a=new FixedAssetSalePostingPlan.Accounts(1101,1102,1103,1104,1106,1107,1108);
        return new Prepared(1,11,r,"Synthetic asset","Synthetic customer",a,
                FixedAssetSalePostingPlan.calculate(r,b("1000"),b(fund),a));
    }
    private static Prepared standard(){return prepared(request("2026-02-15","950","22"),"100");}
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
            boolean inv="SALES_INVOICE".equals(args[2]);
            ResultSet rs=proxy(ResultSet.class,(p,m,a)->switch(m.getName()){
                case "getLong" -> ((Integer)a[0])==1?(inv?1L:2L):seq;
                case "getInt" -> 5;
                case "getString" -> inv?"F-":"JE-";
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
    private static FixedAssetSalePreparationService prep(Outcome o){
        return new FixedAssetSalePreparationService(null,null,null,null,null){
            @Override public Outcome prepare(FixedAssetSaleRequest r){return o;}
        };
    }
    @Test void newSaleUsesPreparedOutcome(){
        var jdbc=new FakeJdbc();tx();
        var result=new FixedAssetSalePostingService(prep(standard()),new FixedAssetSalePostingWriter(jdbc)).post(standard().request());
        assertFalse(result.replayed());assertTrue(result.saleId()>0);
        assertEquals(1,jdbc.count("INSERT INTO fixed_asset_sale"));
    }
    @Test void replayNeverWrites(){
        var jdbc=new FakeJdbc();
        var result=new FixedAssetSalePostingService(prep(new Replay(45)),new FixedAssetSalePostingWriter(jdbc)).post(standard().request());
        assertEquals(45,result.saleId());assertTrue(result.replayed());assertTrue(jdbc.writes.isEmpty());
    }
    @Test void noTransactionRejected(){
        var jdbc=new FakeJdbc();
        assertThrows(BusinessException.class,()->new FixedAssetSalePostingWriter(jdbc).post(standard()));
        assertTrue(jdbc.writes.isEmpty());
    }
    @Test void readOnlyRejected(){
        var jdbc=new FakeJdbc();tx();TransactionSynchronizationManager.setCurrentTransactionReadOnly(true);
        assertThrows(BusinessException.class,()->new FixedAssetSalePostingWriter(jdbc).post(standard()));
        assertTrue(jdbc.writes.isEmpty());
    }
    @Test void documentAndJournalContent(){
        var jdbc=new FakeJdbc();tx();new FixedAssetSalePostingWriter(jdbc).post(standard());
        assertEquals(List.of(11L,1L,11L,1L,10L),jdbc.writes.get(0).args);
        assertEquals(List.of(12L,1L,11L,2L,10L),jdbc.writes.get(1).args);
        var invoice=jdbc.first("INSERT INTO invoice (");
        assertTrue(invoice.sql.contains("'FIXED_ASSET_SALE'")&&invoice.sql.contains("'ISSUED'"));
        assertTrue(invoice.args.contains("F-00010")&&invoice.args.contains(b("1159.00")));
        var due=jdbc.first("INSERT INTO payment_due");
        assertTrue(due.args.contains(LocalDate.parse("2026-03-17"))&&due.args.contains(b("1159.00")));
        assertEquals(2,jdbc.count("INSERT INTO journal_entry ("));
        assertEquals(7,jdbc.count("INSERT INTO journal_entry_line"));
        assertTrue(jdbc.writes.getLast().sql.contains("INSERT INTO fixed_asset_sale"));
        assertTrue(jdbc.first("INSERT INTO fixed_asset_sale").args.contains(b("50.00")));
    }
    @Test void lossZeroVatAndResaleAnchor(){
        var jdbc=new FakeJdbc();jdbc.existing=true;tx();
        new FixedAssetSalePostingWriter(jdbc).post(prepared(request("2026-02-15","500","0"),"100"));
        assertEquals(1,jdbc.count("UPDATE fixed_asset_disposal"));
        assertEquals(0,jdbc.count("INSERT INTO fixed_asset_disposal"));
        assertTrue(jdbc.first("UPDATE fixed_asset_disposal").args.contains(b("400.00")));
        assertEquals(6,jdbc.count("INSERT INTO journal_entry_line"));
    }
    @Test void missingSequenceNoWrites(){
        var jdbc=new FakeJdbc();jdbc.missingSequence=true;tx();
        assertThrows(BusinessException.class,()->new FixedAssetSalePostingWriter(jdbc).post(standard()));
        assertTrue(jdbc.writes.isEmpty());
    }
    @Test void exhaustedSequenceNoWrites(){
        var jdbc=new FakeJdbc();jdbc.seq=Long.MAX_VALUE;tx();
        assertThrows(BusinessException.class,()->new FixedAssetSalePostingWriter(jdbc).post(standard()));
        assertTrue(jdbc.writes.isEmpty());
    }
    @Test void invalidDueDateNoWrites(){
        var jdbc=new FakeJdbc();tx();
        var p=prepared(request("9999-12-20","950","22"),"100");
        assertThrows(BusinessException.class,()->new FixedAssetSalePostingWriter(jdbc).post(p));
        assertTrue(jdbc.writes.isEmpty());
    }
    @Test void failedWriteStopsImmediately(){
        var jdbc=new FakeJdbc();jdbc.failOn="INSERT INTO payment_due";tx();
        assertThrows(IllegalStateException.class,()->new FixedAssetSalePostingWriter(jdbc).post(standard()));
        assertEquals(0,jdbc.count("INSERT INTO journal_entry ("));
        assertEquals(0,jdbc.count("INSERT INTO fixed_asset_sale"));
    }
    @Test void zeroAffectedRowsStopsImmediately(){
        var jdbc=new FakeJdbc();jdbc.badWrite=true;tx();
        assertThrows(IllegalStateException.class,()->new FixedAssetSalePostingWriter(jdbc).post(standard()));
        assertEquals(1,jdbc.writes.size());
    }
    @Test void numberingContract(){
        assertEquals("F-00012",FixedAssetSalePostingWriter.number("F-",12,5));
        assertEquals("123",FixedAssetSalePostingWriter.number(null,123,2));
        assertThrows(BusinessException.class,()->FixedAssetSalePostingWriter.number("X",0,5));
        assertThrows(BusinessException.class,()->FixedAssetSalePostingWriter.number("X",1,50));
    }
}
