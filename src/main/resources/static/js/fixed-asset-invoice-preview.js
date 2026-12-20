(() => {
    'use strict';
    // Values come from the server's canonical DECIMAL, not localized user input.
    function parseCents(value) {
        if (!/^[0-9]+(?:\.[0-9]{1,2})?$/.test(value || '')) return null;
        const [whole, fraction = ''] = value.split('.');
        const cents = BigInt(whole) * 100n + BigInt(fraction.padEnd(2, '0'));
        return cents > 0n && cents <= 999999999999999n ? cents : null;
    }
    function formatCents(cents) {
        return (cents / 100n).toString().replace(/\B(?=(\d{3})+(?!\d))/g, '.')
            + ',' + (cents % 100n).toString().padStart(2, '0');
    }
    function firstQuota(cents, months) {
        const n = BigInt(months);
        return (2n * cents + n) / (2n * n);
    }
    function finalYear(date, months) {
        const match = /^(\d{4})-(\d{2})-\d{2}$/.exec(date);
        if (!match) return null;
        return Number(match[1]) + Math.floor((Number(match[2]) - 1 + months - 1) / 12);
    }
    for (const form of document.querySelectorAll('.fa-invoice-capitalize')) {
        const category = form.elements.categoryId;
        const life = form.elements.lifeMonths;
        const date = form.elements.inService;
        const button = form.querySelector('button[type="submit"]');
        const text = (selector, value) => { form.querySelector(selector).textContent = value; };
        const cents = parseCents(form.dataset.cost);
        const source = form.dataset.source || '';
        function refresh() {
            const data = category.selectedOptions[0]?.dataset || {};
            const debit = data.debit || '';
            const inherited = !life.value;
            life.placeholder = data.life || 'Da categoria';
            text('[data-life-help]', inherited && data.life
                ? 'Durata ereditata dalla categoria: ' + data.life + ' mesi.'
                : inherited ? 'Lascia vuoto per utilizzare la durata della categoria.'
                : 'Durata personalizzata.');
            const raw = life.value || data.life || '';
            const months = /^[0-9]+$/.test(raw) ? Number(raw) : 0;
            const validLife = Number.isInteger(months) && months >= 1 && months <= 600;
            const year = validLife ? finalYear(date.value, months) : null;
            const validPlan = validLife && cents !== null && cents >= BigInt(months)
                && year !== null && year <= 9999 && date.validity.valid;
            const ready = !!category.value && !!debit && !!source && validPlan;
            text('[data-debit-label]', debit || '—');
            text('[data-credit-label]', source || '—');
            text('[data-debit-amount]', debit && cents !== null ? formatCents(cents) : '—');
            text('[data-credit-amount]', source && cents !== null ? formatCents(cents) : '—');
            text('[data-monthly]', ready ? formatCents(firstQuota(cents, months)) + ' €' : '—');
            text('[data-plan-help]', ready
                ? 'Vita utile: ' + months + ' mesi (' + (inherited ? 'da categoria' : 'personalizzata') + ').'
                : 'Verifica categoria, durata e data di entrata in funzione.');
            let error = '';
            if (!source) error = 'Scrittura originale della fattura non verificabile: capitalizzazione non disponibile.';
            else if (category.value && !debit) error = 'La categoria non ha cinque conti distinti e validamente autorizzati. Verifica la configurazione.';
            else if (category.value && !validLife) error = 'Indica una durata da 1 a 600 mesi.';
            else if (category.value && cents === null) error = 'Imponibile non valido.';
            else if (category.value && validLife && cents < BigInt(months)) error = 'Importo insufficiente: ogni quota deve valere almeno un centesimo.';
            else if (category.value && validLife && (year === null || year > 9999 || !date.validity.valid))
                error = 'Verifica la data: il piano deve iniziare dalla data fattura e terminare entro il 9999.';
            text('[data-preview-error]', error);
            button.disabled = !ready;
        }
        form.addEventListener('input', refresh);
        form.addEventListener('change', refresh);
        form.addEventListener('submit', event => {
            refresh();
            if (button.disabled || !form.checkValidity()) {
                event.preventDefault();
                form.reportValidity();
            }
        });
        refresh();
    }
})();
