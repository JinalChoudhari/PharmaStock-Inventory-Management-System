package com.pharmastock.service;

import com.pharmastock.entity.MedicineBatch;
import com.pharmastock.entity.MovementType;
import com.pharmastock.entity.StockMovement;
import com.pharmastock.repository.BatchRepository;
import com.pharmastock.repository.StockMovementRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** Writes the stock ledger. Callers change the batch quantities, then call record(). */
@Service
public class StockService {
    private final StockMovementRepository movementRepository;
    private final BatchRepository batchRepository;
    private final UserService userService;

    public StockService(StockMovementRepository movementRepository, BatchRepository batchRepository, UserService userService) {
        this.movementRepository = movementRepository;
        this.batchRepository = batchRepository;
        this.userService = userService;
    }

    @Transactional
    public StockMovement record(MedicineBatch batch, int saleableDelta, MovementType type, String referenceType,
                                Long referenceId, String note) {
        batchRepository.save(batch);
        StockMovement m = new StockMovement();
        m.setMedicine(batch.getMedicine());
        m.setBatch(batch);
        m.setType(type);
        m.setQuantity(saleableDelta);
        m.setBalanceAfter(batch.getSaleableQty());
        m.setReferenceType(referenceType);
        m.setReferenceId(referenceId);
        m.setNote(note != null && note.length() > 255 ? note.substring(0, 255) : note);
        m.setPerformedBy(userService.current());
        return movementRepository.save(m);
    }
}
