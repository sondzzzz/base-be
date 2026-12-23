package com.viettel.erp;

import lombok.RequiredArgsConstructor;
import org.springframework.boot.CommandLineRunner;
import org.springframework.stereotype.Component;

@Component
@RequiredArgsConstructor
public class Test  implements CommandLineRunner {
//    private final EvDrivenProductRepository repository;

    @Override
    public void run(String... args) {
//        List<EvDrivenProduct> products =
//            repository.findBySurveyId("SURVEY001");
//
//        products.forEach(product ->
//            log.info("Product: {}", product)
//        );
//
//        boolean exists =
//            repository.existsByDrivenIdAndDrivenId(
//                "DRIVEN001",
//                "DRIVEN002"
//            );
        System.out.println(123123);
    }
}
