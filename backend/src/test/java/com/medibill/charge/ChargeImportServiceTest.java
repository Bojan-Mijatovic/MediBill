package com.medibill.charge;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.LocalDate;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.transaction.annotation.Transactional;

@SpringBootTest
@Transactional
class ChargeImportServiceTest {

    @Autowired
    ChargeImportService importer;

    @Autowired
    ChargeRepository charges;

    private List<Charge> of(String fiscalCode) {
        return charges.findByFiscalCodeIgnoreCaseAndStatusOrderByServiceDateAscIdAsc(fiscalCode, Charge.APERTO);
    }

    @Test
    void importsTheVisitsOfADayAtTheTariffOfTheProvider() {
        ImportResult r = importer.importDay(LocalDate.of(2026, 11, 4));
        assertThat(r.visits()).isEqualTo(1);
        assertThat(of("FRRGLI90E50A794K")).extracting(Charge::getTariffCode, Charge::getAmount)
                .containsExactly(org.assertj.core.groups.Tuple.tuple("95.02", new java.math.BigDecimal("22.50")));
    }
}
