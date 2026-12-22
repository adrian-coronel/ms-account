package com.example.cbredis.msaccount.fee;

import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

// TODO (Persona B): devolver PercentageFeeStrategy cuando accountType sea "PREMIUM".
// Por ahora siempre devuelve la comision fija.
@Component
@RequiredArgsConstructor
public class FeeStrategySelector {

    private final FixedFeeStrategy fixedFeeStrategy;

    public FeeStrategy select(String accountType) {
        return fixedFeeStrategy;
    }

}
