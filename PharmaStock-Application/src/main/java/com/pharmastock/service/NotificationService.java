package com.pharmastock.service;

import com.pharmastock.entity.*;
import com.pharmastock.exception.ResourceNotFoundException;
import com.pharmastock.repository.*;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.context.event.ApplicationReadyEvent;
import org.springframework.context.event.EventListener;
import org.springframework.data.domain.PageRequest;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Collection;
import java.util.List;
import java.util.Set;

@Service
public class NotificationService {
    private static final Logger log = LoggerFactory.getLogger(NotificationService.class);
    private static final Set<String> ALL_ROLES = Set.of("ADMIN", "MANAGER", "STAFF");
    private static final Set<String> OPS_ROLES = Set.of("ADMIN", "MANAGER");

    private final NotificationRepository notificationRepository;
    private final UserRepository userRepository;
    private final MedicineRepository medicineRepository;
    private final BatchRepository batchRepository;
    private final PurchaseOrderRepository purchaseOrderRepository;
    private final ProfileService profileService;

    public NotificationService(NotificationRepository notificationRepository, UserRepository userRepository,
                               MedicineRepository medicineRepository, BatchRepository batchRepository,
                               PurchaseOrderRepository purchaseOrderRepository, ProfileService profileService) {
        this.notificationRepository = notificationRepository;
        this.userRepository = userRepository;
        this.medicineRepository = medicineRepository;
        this.batchRepository = batchRepository;
        this.purchaseOrderRepository = purchaseOrderRepository;
        this.profileService = profileService;
    }

    // ---- creation ----

    @Transactional
    public void notifyRoles(Collection<String> roles, NotificationType type, NotificationPriority priority,
                            String title, String message, String link, String dedupeKey) {
        List<User> users = userRepository.findByRoleNameInAndActiveTrue(new ArrayList<>(roles));
        for (User u : users) {
            create(u, type, priority, title, message, link, dedupeKey);
        }
    }

    @Transactional
    public void notifyUser(User user, NotificationType type, NotificationPriority priority,
                           String title, String message, String link) {
        create(user, type, priority, title, message, link, null);
    }

    private void create(User user, NotificationType type, NotificationPriority priority,
                        String title, String message, String link, String dedupeKey) {
        if (dedupeKey != null && notificationRepository.existsByUserIdAndDedupeKey(user.getId(), dedupeKey)) return;
        Notification n = new Notification();
        n.setUser(user);
        n.setType(type);
        n.setPriority(priority);
        n.setTitle(title.length() > 120 ? title.substring(0, 117) + "..." : title);
        n.setMessage(message.length() > 500 ? message.substring(0, 497) + "..." : message);
        n.setLink(link);
        n.setDedupeKey(dedupeKey);
        notificationRepository.save(n);
    }

    // ---- reading ----

    @Transactional(readOnly = true)
    public List<Notification> recent(Long userId, int count) {
        return notificationRepository.findByUserIdOrderByIdDesc(userId, PageRequest.of(0, count));
    }

    @Transactional(readOnly = true)
    public List<Notification> history(Long userId) {
        return notificationRepository.findByUserIdOrderByIdDesc(userId, PageRequest.of(0, 300));
    }

    @Transactional(readOnly = true)
    public long unreadCount(Long userId) {
        return notificationRepository.countByUserIdAndReadFlagFalse(userId);
    }

    /** Marks a notification read (only if it belongs to the user) and returns it. */
    @Transactional
    public Notification markRead(Long id, Long userId) {
        Notification n = notificationRepository.findById(id).orElseThrow(() -> new ResourceNotFoundException("Notification not found"));
        if (!n.getUser().getId().equals(userId)) throw new ResourceNotFoundException("Notification not found");
        n.setReadFlag(true);
        return notificationRepository.save(n);
    }

    @Transactional
    public void markAllRead(Long userId) {
        notificationRepository.markAllRead(userId);
    }

    // ---- automatic alerts ----

    /** Raises low-stock / out-of-stock alerts for one medicine (called after sales, adjustments, returns). */
    @Transactional
    public void checkStockLevel(Medicine m) {
        if (!m.isActive()) return;
        LocalDate today = LocalDate.now();
        long saleable = batchRepository.saleableFor(m.getId(), today);
        if (saleable <= 0) {
            if (batchRepository.countByMedicineId(m.getId()) > 0) {
                notifyRoles(ALL_ROLES, NotificationType.OUT_OF_STOCK, NotificationPriority.HIGH, "Out of stock",
                        m.getName() + " has no saleable stock left.", "/alerts/low-stock", "OUT:" + m.getId() + ":" + today);
            }
        } else if (saleable <= m.getReorderLevel()) {
            notifyRoles(ALL_ROLES, NotificationType.LOW_STOCK, NotificationPriority.MEDIUM, "Low stock",
                    m.getName() + " is down to " + saleable + " units (reorder level " + m.getReorderLevel() + ").",
                    "/alerts/low-stock", "LOW:" + m.getId() + ":" + today);
        }
    }

    @Scheduled(cron = "${pharmastock.alert-scan-cron:0 0 * * * *}")
    @Transactional
    public void scheduledScan() {
        scanAlerts();
    }

    @EventListener(ApplicationReadyEvent.class)
    @Transactional
    public void initialScan() {
        scanAlerts();
    }

    /** Full scan: stock levels, expired batches, near-expiry batches and pending purchase orders. */
    @Transactional
    public void scanAlerts() {
        try {
            LocalDate today = LocalDate.now();
            for (Medicine m : medicineRepository.findByActiveTrueOrderByNameAsc()) {
                checkStockLevel(m);
            }
            for (MedicineBatch b : batchRepository.expiredWithStock(today)) {
                notifyRoles(ALL_ROLES, NotificationType.EXPIRED, NotificationPriority.HIGH, "Expired batch",
                        b.getMedicine().getName() + " batch " + b.getBatchNumber() + " expired on " + b.getExpiryDate()
                                + " (" + b.getSaleableQty() + " units still on shelf). It is blocked from sale.",
                        "/alerts/expiry", "EXP:" + b.getId() + ":" + today);
            }
            int days = profileService.get().getExpiryAlertDays();
            for (MedicineBatch b : batchRepository.expiringBetween(today, today.plusDays(days))) {
                notifyRoles(ALL_ROLES, NotificationType.NEAR_EXPIRY, NotificationPriority.MEDIUM, "Batch near expiry",
                        b.getMedicine().getName() + " batch " + b.getBatchNumber() + " expires in " + b.getDaysToExpiry()
                                + " days (" + b.getExpiryDate() + ").", "/alerts/expiry", "NEAR:" + b.getId() + ":" + today);
            }
            long pending = purchaseOrderRepository.countByStatusIn(List.of(PurchaseStatus.PENDING, PurchaseStatus.PARTIALLY_RECEIVED));
            if (pending > 0) {
                notifyRoles(OPS_ROLES, NotificationType.PENDING_PURCHASE, NotificationPriority.LOW, "Purchase orders awaiting receipt",
                        pending + " purchase order(s) are waiting for stock to be received.", "/purchases?status=PENDING", "PO:" + today);
            }
        } catch (RuntimeException ex) {
            log.warn("Alert scan failed: {}", ex.getMessage());
        }
    }
}
