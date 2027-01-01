package com.example.shop.account;

import jakarta.validation.Valid;
import jakarta.validation.constraints.*;
import java.math.BigDecimal;
import java.security.Principal;
import java.time.OffsetDateTime;
import java.util.List;
import org.springframework.http.HttpStatus;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.server.ResponseStatusException;

/** The signed-in customer's own orders and saved addresses. Needs a login (anyRequest in SecurityConfig). */
@RestController
@RequestMapping("/api/account")
public class AccountController {
    public record MyOrder(String orderNo, String status, BigDecimal total, int items, String firstItem, OffsetDateTime createdAt) {}
    public record Addr(long id, String recipient, String phone, String line1, String line2, String city, String state,
                       String pinCode, boolean isDefault) {}
    public record AddrForm(@NotBlank @Size(max = 100) String recipient, @NotNull @Pattern(regexp = "[6-9][0-9]{9}") String phone,
                           @NotBlank @Size(max = 200) String line1, @Size(max = 200) String line2,
                           @NotBlank @Size(max = 80) String city, @NotBlank @Size(max = 80) String state,
                           @NotNull @Pattern(regexp = "[1-9][0-9]{5}") String pinCode, boolean isDefault) {}

    private static final int MAX_ADDRESSES = 10;
    private final JdbcClient jdbc;

    public AccountController(JdbcClient jdbc) {
        this.jdbc = jdbc;
    }

    private long userId(Principal p) {
        return jdbc.sql("select id from app_user where lower(email) = lower(:e)").param("e", p.getName()).query(Long.class).optional()
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.UNAUTHORIZED));
    }

    /**
     * Orders placed as a guest with this email belong to the account once the email is verified (Google sign-in
     * and verified password accounts). Until then they stay guest orders, reachable by their own link only.
     */
    private void claimGuestOrders(long userId, String email) {
        jdbc.sql("""
                update orders set user_id = :u
                 where user_id is null and lower(contact_email) = lower(:e)
                   and exists (select 1 from app_user where id = :u and email_verified)
                """).param("u", userId).param("e", email).update();
    }

    @GetMapping("/orders")
    @Transactional
    List<MyOrder> orders(Principal p) {
        claimGuestOrders(userId(p), p.getName());
        return jdbc.sql("""
                select o.order_no, o.status, o.total, (select coalesce(sum(quantity), 0) from order_item where order_id = o.id)::int,
                       (select title from order_item where order_id = o.id order by id limit 1), o.created_at
                  from orders o where o.user_id = :u order by o.created_at desc limit 100
                """).param("u", userId(p)).query((rs, i) -> new MyOrder(rs.getString(1), rs.getString(2), rs.getBigDecimal(3), rs.getInt(4),
                rs.getString(5), rs.getObject(6, OffsetDateTime.class))).list();
    }

    private List<Addr> addresses(long u) {
        return jdbc.sql("select id, recipient, phone, line1, line2, city, state, pin_code, is_default from address where user_id = :u order by is_default desc, id desc")
                .param("u", u).query((rs, i) -> new Addr(rs.getLong(1), rs.getString(2), rs.getString(3), rs.getString(4), rs.getString(5),
                        rs.getString(6), rs.getString(7), rs.getString(8), rs.getBoolean(9))).list();
    }

    @GetMapping("/addresses")
    List<Addr> list(Principal p) {
        return addresses(userId(p));
    }

    @PostMapping("/addresses")
    @Transactional
    List<Addr> add(Principal p, @Valid @RequestBody AddrForm f) {
        var u = userId(p);
        int count = jdbc.sql("select count(*) from address where user_id = :u").param("u", u).query(Integer.class).single();
        if (count >= MAX_ADDRESSES) throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "You can save up to " + MAX_ADDRESSES + " addresses. Remove one first.");
        boolean def = f.isDefault() || count == 0;
        if (def) jdbc.sql("update address set is_default = false where user_id = :u").param("u", u).update();
        jdbc.sql("""
                insert into address(user_id, recipient, phone, line1, line2, city, state, pin_code, is_default)
                values (:u, :r, :ph, :l1, :l2, :c, :s, :pin, :d)
                """).param("u", u).param("r", f.recipient().strip()).param("ph", f.phone()).param("l1", f.line1().strip())
                .param("l2", f.line2() == null || f.line2().isBlank() ? null : f.line2().strip()).param("c", f.city().strip())
                .param("s", f.state().strip()).param("pin", f.pinCode()).param("d", def).update();
        return addresses(u);
    }

    @PutMapping("/addresses/{id}/default")
    @Transactional
    List<Addr> makeDefault(Principal p, @PathVariable long id) {
        var u = userId(p);
        jdbc.sql("update address set is_default = (id = :id) where user_id = :u").param("id", id).param("u", u).update();
        return addresses(u);
    }

    @DeleteMapping("/addresses/{id}")
    @Transactional
    List<Addr> remove(Principal p, @PathVariable long id) {
        var u = userId(p);
        jdbc.sql("delete from address where id = :id and user_id = :u").param("id", id).param("u", u).update();
        // keep one default if any address is left
        jdbc.sql("update address set is_default = true where id = (select id from address where user_id = :u order by id desc limit 1) "
                + "and not exists (select 1 from address where user_id = :u and is_default)").param("u", u).update();
        return addresses(u);
    }
}
