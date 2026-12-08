package lt.samata;

import io.swagger.v3.oas.annotations.enums.SecuritySchemeType;
import io.swagger.v3.oas.annotations.security.SecurityScheme;
import lt.samata.domain.EstimateRequestValidator;
import lt.samata.domain.discount.DiscountRule;
import lt.samata.domain.discount.LargeOrderDiscount;
import lt.samata.domain.discount.PromotionDiscount;
import lt.samata.domain.discount.RegularCustomerDiscount;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.context.annotation.Bean;

@SpringBootApplication
@SecurityScheme(name = "basic", type = SecuritySchemeType.HTTP, scheme = "basic") // "Authorize" button in Swagger UI
public class EstimateApplication {

    public static void main(String[] args) {
        SpringApplication.run(EstimateApplication.class, args);
    }

    /*
     * The core module knows nothing about Spring. Every discount rule the system offers is registered here under a name;
     * each workshop chooses in its settings which of these names it uses (column workshop.discount_rules).
     */

    @Bean
    EstimateRequestValidator estimateRequestValidator() {
        return new EstimateRequestValidator();
    }

    @Bean("promotion")
    DiscountRule promotionDiscount() {
        return new PromotionDiscount();
    }

    @Bean("regularCustomer")
    DiscountRule regularCustomerDiscount() {
        return new RegularCustomerDiscount();
    }

    @Bean("largeOrder")
    DiscountRule largeOrderDiscount() {
        return new LargeOrderDiscount();
    }
}
