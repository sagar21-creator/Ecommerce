package com.example.shop.returns;

import com.example.shop.order.OrderService;
import java.util.List;
import java.util.Set;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.http.HttpStatus;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;
import tools.jackson.databind.json.JsonMapper;

/** A customer asks to return items from a delivered order. The shop decides in the admin panel. */
@Service
public class ReturnService {
    public record ItemClaim(long orderItemId, int quantity, String reason) {}
    public record Claim(List<ItemClaim> items, String note, List<String> evidence) {}

    private static final Set<String> REASONS = Set.of("DAMAGED", "EXPIRED", "NOT_AS_SHOWN", "WRONG_ITEM");
    private final JdbcClient jdbc;
    private final OrderService orders;
    private final EvidenceStore evidence;
    private final JsonMapper json;
    private final ApplicationEventPublisher events;

    public ReturnService(JdbcClient jdbc, OrderService orders, EvidenceStore evidence, JsonMapper json, ApplicationEventPublisher events) {
        this.jdbc = jdbc;
        this.orders = orders;
        this.evidence = evidence;
        this.json = json;
        this.events = events;
    }

    @Transactional
    public void file(String orderNo, Long userId, String token, Claim c) {
        // the order view already checks who may see it, and tells us what can still be returned
        var order = orders.require(orderNo, userId, token);
        if (!order.canReturn()) {
            throw bad("This order can no longer be returned. Returns are accepted for a few days after delivery.");
        }
        if (c.items() == null || c.items().isEmpty()) throw bad("Choose at least one item");
        var files = c.evidence() == null ? List.<String>of() : c.evidence();
        if (files.size() > EvidenceStore.MAX_FILES) throw bad("Too many files");
        for (var f : files) {
            if (!f.startsWith(orderNo + "-") || !evidence.exists(f)) throw bad("A file could not be found. Add it again.");
        }
        var note = c.note() == null ? null : c.note().strip();
        if (note != null && note.length() > 500) throw bad("Note is too long");

        // One request at a time per order. Without this lock two requests sent together both see the full quantity
        // as returnable and both succeed, so the same item could be returned twice.
        jdbc.sql("select id from orders where order_no = :n for update").param("n", orderNo).query(Long.class).single();

        var seen = new java.util.HashSet<Long>();
        String evidenceJson = json.writeValueAsString(files);
        for (var claim : c.items()) {
            if (!seen.add(claim.orderItemId())) throw bad("An item is listed twice");
            if (!REASONS.contains(claim.reason())) throw bad("Choose a reason for each item");
            var item = order.items().stream().filter(i -> i.id() == claim.orderItemId()).findFirst()
                    .orElseThrow(() -> bad("Item is not part of this order"));
            // counted again now that the order is locked, so it includes requests that finished a moment ago
            int left = jdbc.sql("""
                    select i.quantity - coalesce((select sum(r.quantity) from return_request r
                                                   where r.order_item_id = i.id and r.status <> 'REJECTED'), 0)
                      from order_item i where i.id = :id
                    """).param("id", claim.orderItemId()).query(Integer.class).single();
            if (claim.quantity() < 1 || claim.quantity() > left) {
                throw bad(left <= 0 ? item.title() + " was already reported" : "You can return at most " + left + " of " + item.title());
            }
            jdbc.sql("""
                    insert into return_request(order_item_id, order_id, quantity, reason, evidence_urls, note)
                    select :item, o.id, :q, :r, cast(:e as jsonb), :n from orders o where o.order_no = :no
                    """).param("item", claim.orderItemId()).param("q", claim.quantity()).param("r", claim.reason())
                    .param("e", evidenceJson).param("n", note).param("no", orderNo).update();
        }
        events.publishEvent(new ReturnEvents.Requested(orderNo));
    }

    private static ResponseStatusException bad(String m) { return new ResponseStatusException(HttpStatus.BAD_REQUEST, m); }
}
