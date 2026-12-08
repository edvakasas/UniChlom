package lt.samata.service;

import java.util.List;

/** A workshop's own settings as the API shows them: the discount rules it uses and the ones it could switch on. */
public record WorkshopSettings(String workshop, List<String> discountRules, List<String> availableDiscountRules) {
}
