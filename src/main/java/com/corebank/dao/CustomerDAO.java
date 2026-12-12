package com.corebank.dao;

import com.corebank.config.DatabaseConfig;
import com.corebank.exception.DatabaseOperationException;
import com.corebank.model.Customer;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.sql.Timestamp;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

public class CustomerDAO {

    private final DatabaseConfig dbConfig = DatabaseConfig.getInstance();

    public Customer createCustomer(Customer customer) throws DatabaseOperationException {
        String sql = "INSERT INTO customers (full_name, email, phone, pan_number) VALUES (?, ?, ?, ?)";
        try (Connection conn = dbConfig.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql, Statement.RETURN_GENERATED_KEYS)) {

            ps.setString(1, customer.getFullName());
            ps.setString(2, customer.getEmail());
            ps.setString(3, customer.getPhone());
            ps.setString(4, customer.getPanNumber().toUpperCase());

            ps.executeUpdate();
            try (ResultSet keys = ps.getGeneratedKeys()) {
                if (keys.next()) {
                    customer.setCustomerId(keys.getInt(1));
                }
            }
            return customer;
        } catch (SQLException e) {
            throw new DatabaseOperationException("Error creating customer: " + e.getMessage(), e);
        }
    }

    public Optional<Customer> findById(int customerId) throws DatabaseOperationException {
        String sql = "SELECT customer_id, full_name, email, phone, pan_number, created_at "
                   + "FROM customers WHERE customer_id = ?";
        try (Connection conn = dbConfig.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {

            ps.setInt(1, customerId);
            try (ResultSet rs = ps.executeQuery()) {
                if (rs.next()) {
                    return Optional.of(mapRow(rs));
                }
                return Optional.empty();
            }
        } catch (SQLException e) {
            throw new DatabaseOperationException("Error fetching customer " + customerId, e);
        }
    }

    public List<Customer> findAll() throws DatabaseOperationException {
        String sql = "SELECT customer_id, full_name, email, phone, pan_number, created_at "
                   + "FROM customers ORDER BY customer_id";
        List<Customer> customers = new ArrayList<>();
        try (Connection conn = dbConfig.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql);
             ResultSet rs = ps.executeQuery()) {

            while (rs.next()) {
                customers.add(mapRow(rs));
            }
            return customers;
        } catch (SQLException e) {
            throw new DatabaseOperationException("Error listing customers", e);
        }
    }

    private Customer mapRow(ResultSet rs) throws SQLException {
        Timestamp ts = rs.getTimestamp("created_at");
        return new Customer(
                rs.getInt("customer_id"),
                rs.getString("full_name"),
                rs.getString("email"),
                rs.getString("phone"),
                rs.getString("pan_number"),
                ts != null ? ts.toLocalDateTime() : null
        );
    }
}
