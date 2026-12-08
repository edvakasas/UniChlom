package lt.samata.domain.discount;

import lt.samata.domain.CarClass;
import lt.samata.domain.Estimate;
import lt.samata.domain.EstimateCalculator;
import lt.samata.domain.EstimateRequest;
import lt.samata.domain.EstimateRequest.PartRequest;
import lt.samata.domain.EstimateRequestValidator;
import lt.samata.domain.PriceList;
import lt.samata.domain.WorkItem;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;

/** The two checks of quality scenario 4.1 (Stage I design document), with "Autoservisas Alfa" prices. */
class LargeOrderDiscountTest {

    private static final PriceList ALFA = new PriceList(
            money("40.00"), money("20"), money("5"), money("21"),
            Map.of(CarClass.LENGVASIS, money("1.00"),
                    CarClass.VISUREIGIS, money("1.20"),
                    CarClass.MIKROAUTOBUSAS, money("1.30")),
            Map.of("D01", new WorkItem("D01", "Priekinių stabdžių kaladėlių keitimas", money("1.0"), "PRIEKINIAI_RATAI", money("0.4"), null),
                    "D02", new WorkItem("D02", "Priekinių stabdžių diskų keitimas", money("1.6"), "PRIEKINIAI_RATAI", money("0.4"), null),
                    "D05", new WorkItem("D05", "Kompiuterinė diagnostika", money("0.5"), null, null, money("20"))));

    private final EstimateCalculator calculator = new EstimateCalculator(new EstimateRequestValidator(),
            List.of(new PromotionDiscount(), new RegularCustomerDiscount(), new LargeOrderDiscount()));

    @Test
    void atLeastThreeHours_tenPercentBeatsRegularCustomerFive_promotionTwentyStays() {
        // 0.8 + 2.0 + 0.6 = 3.4 h >= 3.0 h
        Estimate estimate = calculator.calculate(brakesOrder("VISUREIGIS"), ALFA);

        assertThat(estimate.laborLines()).extracting(Estimate.LaborLine::finalPrice)
                .usingComparatorForType(BigDecimal::compareTo, BigDecimal.class)
                .containsExactly(money("28.80"), money("72.00"), money("19.20"));
        assertThat(estimate.laborTotal()).isEqualByComparingTo("120.00");
        assertThat(estimate.subtotal()).isEqualByComparingTo("264.00");
        assertThat(estimate.vat()).isEqualByComparingTo("55.44");
        assertThat(estimate.total()).isEqualByComparingTo("319.44");
    }

    @Test
    void underThreeHours_noLargeOrderDiscount() {
        // LENGVASIS: 0.6 + 1.6 + 0.5 = 2.7 h < 3.0 h, so D01 and D02 keep 5 % and D05 its 20 % promotion
        Estimate estimate = calculator.calculate(brakesOrder("LENGVASIS"), ALFA);

        assertThat(estimate.laborLines()).extracting(Estimate.LaborLine::finalPrice)
                .usingComparatorForType(BigDecimal::compareTo, BigDecimal.class)
                .containsExactly(money("22.80"), money("60.80"), money("16.00"));
        assertThat(estimate.laborTotal()).isEqualByComparingTo("99.60");
    }

    private static EstimateRequest brakesOrder(String carClass) {
        return new EstimateRequest(carClass, true, List.of("D01", "D02", "D05"),
                List.of(new PartRequest("Stabdžių kaladėlės", money("30.00"), money("1")),
                        new PartRequest("Stabdžių diskai", money("45.00"), money("2"))),
                money("250.00"));
    }

    private static BigDecimal money(String value) {
        return new BigDecimal(value);
    }
}
