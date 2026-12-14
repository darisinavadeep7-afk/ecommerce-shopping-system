package com.ecommerce.dao;

import java.sql.SQLException;
import java.util.List;
import java.util.Optional;

/**
 * Generic DAO contract demonstrating Java Interfaces, Generics, and Abstraction.
 */
public interface GenericDAO<T> {
    Optional<T> findById(int id) throws SQLException;
    List<T> findAll() throws SQLException;
}
