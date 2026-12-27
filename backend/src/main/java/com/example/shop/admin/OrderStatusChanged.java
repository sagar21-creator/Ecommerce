package com.example.shop.admin;

/** Published whenever the shop changes an order's status, so emails and other listeners can react. */
public record OrderStatusChanged(String orderNo, String from, String to) {}
