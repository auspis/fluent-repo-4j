package ch.lazymaple.f4j.repo.testsupport.example;

import java.util.List;

import ch.lazymaple.f4j.repo.functional.FunctionalCrudRepository;
import ch.lazymaple.f4j.repo.functional.FunctionalPagingAndSortingRepository;
import ch.lazymaple.f4j.repo.functional.ReadResult;
import ch.lazymaple.f4j.repo.testsupport.domain.User;

/**
 * Functional repository for User entity.
 * Uses split read/write wrappers with explicit found/not-found/error semantics on reads.
 */
public interface FunctionalUserRepository
        extends FunctionalCrudRepository<User, Long>, FunctionalPagingAndSortingRepository<User, Long> {

    ReadResult<User> findByEmail(String email);

    ReadResult<List<User>> findByName(String name);

    ReadResult<Long> countByActive(Boolean active);

    ReadResult<Boolean> existsByEmail(String email);
}
