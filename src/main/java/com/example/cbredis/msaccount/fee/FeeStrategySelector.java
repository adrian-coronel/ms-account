package com.example.cbredis.msaccount.fee;

import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

// Por ahora siempre devuelve la comision fija.
@Component
@RequiredArgsConstructor
public class FeeStrategySelector {

    private final FixedFeeStrategy fixedFeeStrategy;
    private final PercentageFeeStrategy percentageFeeStrategy;

    public FeeStrategy select(String accountType) {

        // Jose Roncal: Devolver PercentageFeeStrategy cuando accountType sea "PREMIUM".
        if (accountType.equals("PREMIUM")) {
            return percentageFeeStrategy;
        }

        return fixedFeeStrategy;
    }

}
