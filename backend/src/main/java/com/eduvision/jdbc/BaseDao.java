package com.eduvision.jdbc;

import java.util.List;
import java.util.Optional;

/**
 * Minimal generic DAO contract implemented once by {@link BaseJdbcDao} and reused by concrete
 * plain-JDBC DAOs.
 *
 * @param <T>  row model
 * @param <ID> primary-key type
 */
public interface BaseDao<T, ID> {

    Optional<T> findById(ID id);

    List<T> findPage(int offset, int limit);

    long count();

    T insert(T entity);

    void update(T entity);

    boolean deleteById(ID id);
}
