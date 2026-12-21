package com.gestiva.accounting.v2.account.service;

import com.gestiva.accounting.v2.account.entity.Account;
import com.gestiva.accounting.v2.account.repository.AccountRepository;
import com.gestiva.common.exception.BusinessException;
import com.gestiva.platform.company.repository.CompanyRepository;
import com.gestiva.security.company.context.CompanyContext;
import com.gestiva.security.usercontext.TenantContext;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Isolation;
import org.springframework.transaction.annotation.Transactional;

import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;

@Service
public class AccountCreationService {
    private static final int MAX_LEVEL = 8;
    private static final Set<String> TYPES = Set.of("ASSET", "LIABILITY", "EQUITY", "REVENUE", "COST");
    private static final Set<String> NATURES = Set.of("DEBIT", "CREDIT");
    private static final Set<String> RESERVED = Set.of(
            "1000", "1100", "1110", "1120", "1200", "1210", "1500", "1590",
            "2000", "2100", "2110", "2200", "2210", "2220", "3000",
            "4000", "4100", "4500", "5000", "5100", "5200", "5300", "5400", "5500");

    public record Input(String scope, String code, String name, String description,
                        String type, String nature, String kind, String parentId) {}
    public record Parent(Long id, String label) {}
    public record Form(String scope, List<Parent> parents) {}
    private record Scope(long tenant, long company) {
        String token() { return tenant + ":" + company; }
    }

    private final AccountRepository accounts;
    private final CompanyRepository companies;
    private final TenantContext tenantContext;
    private final CompanyContext companyContext;

    public AccountCreationService(AccountRepository accounts, CompanyRepository companies,
                                  TenantContext tenantContext, CompanyContext companyContext) {
        this.accounts = accounts;
        this.companies = companies;
        this.tenantContext = tenantContext;
        this.companyContext = companyContext;
    }

    @Transactional(readOnly = true)
    public Form form() {
        Scope s = scope();
        List<Parent> parents = accounts.findByTenantIdAndCompanyIdOrderByCodeAsc(s.tenant(), s.company())
                .stream().filter(a -> a.isActive() && !a.isLeafAccount()
                        && a.getLevelNo() != null && a.getLevelNo() >= 1 && a.getLevelNo() < MAX_LEVEL)
                .map(a -> new Parent(a.getId(), a.getCode() + " - " + a.getName()
                        + " (" + typeLabel(a.getAccountType()) + ")"))
                .toList();
        return new Form(s.token(), parents);
    }

    @Transactional(isolation = Isolation.READ_COMMITTED)
    public String create(Input input) {
        Scope s = scope();
        if (input == null || !s.token().equals(input.scope())) {
            throw new BusinessException("La società attiva è cambiata. Riapri il modulo prima di salvare.");
        }
        String code = clean(input.code()).toUpperCase(Locale.ROOT);
        String name = clean(input.name());
        String description = clean(input.description());
        if (!code.matches("[A-Z0-9][A-Z0-9._-]{0,29}")) {
            throw new BusinessException("Codice non valido: usa da 1 a 30 lettere, cifre, punti, trattini o underscore.");
        }
        if (name.isEmpty() || name.length() > 180 || description.length() > 500) {
            throw new BusinessException("Indica una denominazione (massimo 180 caratteri) e una descrizione di massimo 500 caratteri.");
        }
        if (input.type() == null || input.nature() == null || !TYPES.contains(input.type()) || !NATURES.contains(input.nature())) {
            throw new BusinessException("Seleziona una tipologia e una natura contabile valide.");
        }
        boolean leaf;
        if ("LEAF".equals(input.kind())) leaf = true;
        else if ("GROUP".equals(input.kind())) leaf = false;
        else throw new BusinessException("Seleziona conto movimentabile oppure raggruppamento.");
        Long parentId = parseParent(input.parentId());
        if (leaf && parentId == null) {
            throw new BusinessException("Un nuovo conto movimentabile deve appartenere a un raggruppamento.");
        }
        if (RESERVED.contains(code)) {
            throw new BusinessException("Il codice è riservato ai conti di sistema.");
        }

        // Same company-level serialization as the fixed-asset role/category services.
        var company = companies.findByTenantIdAndIdForUpdate(s.tenant(), s.company())
                .orElseThrow(() -> new AccessDeniedException("Società non disponibile."));
        if (!company.isActive()) throw new AccessDeniedException("Società non disponibile.");

        if (accounts.existsByTenantIdAndCompanyIdAndCode(s.tenant(), s.company(), code)) {
            throw new BusinessException("Esiste già un conto con questo codice nella società.");
        }
        int level = parentId == null ? 1 : parentLevel(s, parentId, input.type()) + 1;
        if (level > MAX_LEVEL) throw new BusinessException("Profondità massima del piano dei conti raggiunta.");

        Account a = new Account();
        a.setTenantId(s.tenant());
        a.setCompanyId(s.company());
        a.setCode(code);
        a.setName(name);
        a.setDescription(description.isEmpty() ? null : description);
        a.setAccountType(input.type());
        a.setNature(input.nature());
        a.setParentId(parentId);
        a.setLevelNo(level);
        a.setLeafAccount(leaf);
        a.setSystemAccount(false);
        a.setActive(true);
        accounts.saveAndFlush(a);
        return code;
    }

    // Reject invalid chains, cycles, inactive ancestors and cross-company parents.
    // Nature need not match: e.g. a credit-nature depreciation fund is an asset account.
    private int parentLevel(Scope s, Long id, String type) {
        Set<Long> visited = new HashSet<>();
        int firstLevel = -1;
        int expected = -1;
        while (id != null) {
            if (!visited.add(id) || visited.size() > MAX_LEVEL) throw invalidHierarchy();
            Account parent = accounts.findByTenantIdAndCompanyIdAndId(s.tenant(), s.company(), id)
                    .orElseThrow(AccountCreationService::invalidHierarchy);
            Integer level = parent.getLevelNo();
            if (!parent.isActive() || parent.isLeafAccount() || !type.equals(parent.getAccountType())
                    || level == null || level < 1 || level >= MAX_LEVEL
                    || (expected != -1 && level != expected)) throw invalidHierarchy();
            if (firstLevel == -1) firstLevel = level;
            expected = level - 1;
            id = parent.getParentId();
        }
        if (expected != 0) throw invalidHierarchy();
        return firstLevel;
    }

    private static BusinessException invalidHierarchy() {
        return new BusinessException("Scegli un raggruppamento attivo della stessa tipologia e della società corrente, con gerarchia valida.");
    }
    private static Long parseParent(String raw) {
        if (clean(raw).isEmpty()) return null;
        try {
            long id = Long.parseLong(clean(raw));
            if (id > 0) return id;
        } catch (NumberFormatException ignored) { }
        throw invalidHierarchy();
    }
    private static String clean(String value) { return value == null ? "" : value.strip(); }
    private static String typeLabel(String value) {
        if (value == null) return "";
        return switch (value) {
            case "ASSET" -> "Attività"; case "LIABILITY" -> "Passività";
            case "EQUITY" -> "Patrimonio netto"; case "REVENUE" -> "Ricavi";
            case "COST" -> "Costi"; default -> value;
        };
    }
    private Scope scope() {
        var user = tenantContext.getCurrentUserOrNull();
        if (user == null || user.getUserId() == null || user.getAuthorities().stream()
                .noneMatch(a -> "ROLE_ADMIN".equals(a.getAuthority()))) {
            throw new AccessDeniedException("Solo un amministratore può creare conti contabili.");
        }
        Long tenant = tenantContext.getCurrentTenantId();
        Long company = companyContext.resolveCurrentCompanyId();
        if (tenant == null || tenant <= 0 || company == null || company <= 0) {
            throw new AccessDeniedException("Seleziona una società autorizzata.");
        }
        return new Scope(tenant, company);
    }
}
