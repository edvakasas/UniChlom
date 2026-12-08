package lt.samata.domain.discount;

import lt.samata.domain.WorkItem;

import java.math.BigDecimal;
import java.util.Optional;

/**
 * "Didelio užsakymo nuolaida" (quality scenario 4.1 of the Stage I design document): when all labour lines together
 * are billed for at least 3.0 hours (after R1 and R2), every labour line may get 10 %. Like every rule it only
 * proposes a percentage; the calculator still applies the largest one (R4).
 */
public class LargeOrderDiscount implements DiscountRule {

    private static final BigDecimal MIN_HOURS = new BigDecimal("3.0");
    private static final BigDecimal PERCENT = BigDecimal.TEN;

    @Override
    public Optional<BigDecimal> percentFor(WorkItem work, DiscountContext context) {
        if (context.totalBilledHours().compareTo(MIN_HOURS) >= 0) {
            return Optional.of(PERCENT);
        }
        return Optional.empty();
    }
}
