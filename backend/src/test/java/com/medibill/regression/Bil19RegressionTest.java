package com.medibill.regression;

import static org.assertj.core.api.Assertions.assertThat;

import com.medibill.charge.Charge;
import com.medibill.charge.ChargeImportService;
import com.medibill.charge.ChargeRepository;
import com.medibill.charge.ImportResult;
import com.medibill.integration.BookingInfo;
import com.medibill.integration.FakeMediAgendaClient;
import java.time.LocalDate;
import java.time.LocalDateTime;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.transaction.annotation.Transactional;

@SpringBootTest
@Transactional
class Bil19RegressionTest {

    private static final LocalDate DAY = LocalDate.of(2026, 11, 17);

    @Autowired
    ChargeImportService importer;

    @Autowired
    ChargeRepository charges;

    @Autowired
    FakeMediAgendaClient mediAgenda;

    @AfterEach
    void defaults() {
        mediAgenda.reset();
    }

    @Test
    @DisplayName("BIL-19: Import addebiti does not charge a visit whose MediAgenda booking is ANNULLATA")
    void aCancelledBookingIsNotChargedWhileTheOtherVisitsOfTheDayAre() {
        // Costa Andrea cancelled the cardiology visit of 17/11 on 2/11: MediAgenda returns it as ANNULLATA.
        mediAgenda.bookingList.add(new BookingInfo("PR-2026-00590", LocalDateTime.of(2026, 11, 17, 9, 0), "ANNULLATA",
                12L, "Costa Andrea", "CSTNDR75M10F205U", "AMBULATORIO CA_CARDIOLOGIA", "CA_CARDIOLOGIA", null));
        // Another visit of the same day, still confirmed: it must be charged as usual.
        mediAgenda.bookingList.add(mediAgenda.visit("PR-2026-00591", "2026-11-17T10:00", "CONFERMATA", 4, "MS_DERMATOLOGIA"));

        ImportResult r = importer.importDay(DAY);

        assertThat(charges.existsBySourceAndSourceRef(ChargeImportService.VISITA, "PR-2026-00591"))
                .as("the confirmed visit of the day is charged")
                .isTrue();
        assertThat(charges.findByFiscalCodeIgnoreCaseAndStatusOrderByServiceDateAscIdAsc("CSTNDR75M10F205U", Charge.APERTO))
                .as("Costa Andrea's cancelled visit PR-2026-00590 must not be charged")
                .extracting(Charge::getSourceRef, Charge::getTariffCode, Charge::getAmount)
                .isEmpty();
        assertThat(charges.existsBySourceAndSourceRef(ChargeImportService.VISITA, "PR-2026-00590"))
                .as("no charge exists for the ANNULLATA booking PR-2026-00590")
                .isFalse();
        assertThat(r.visits()).as("only the confirmed visit is counted as imported").isEqualTo(1);
        assertThat(r.alreadyImported()).as("a cancelled booking is not 'già presente'").isZero();
    }
}
