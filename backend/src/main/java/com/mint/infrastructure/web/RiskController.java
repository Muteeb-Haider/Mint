package com.mint.infrastructure.web;

import com.mint.application.port.RiskDecisionRepository;
import com.mint.application.service.RiskDecisionNotFoundException;
import com.mint.infrastructure.web.dto.RiskDecisionResponse;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.UUID;

@RestController
@RequestMapping("/api/v1/risk")
public class RiskController {

    private final RiskDecisionRepository riskDecisionRepository;

    public RiskController(RiskDecisionRepository riskDecisionRepository) {
        this.riskDecisionRepository = riskDecisionRepository;
    }

    @GetMapping("/decisions/{transferId}")
    public RiskDecisionResponse getByTransferId(@PathVariable UUID transferId) {
        return RiskDecisionResponse.from(
                riskDecisionRepository.findByTransferId(transferId).orElseThrow(() -> new RiskDecisionNotFoundException(transferId)));
    }
}
