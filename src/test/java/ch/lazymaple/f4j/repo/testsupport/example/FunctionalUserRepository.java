package ch.lazymaple.f4j.repo.testsupport.example;

import java.util.List;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Slice;

import ch.lazymaple.f4j.repo.functional.FunctionalCrudRepository;
import ch.lazymaple.f4j.repo.functional.FunctionalPagingAndSortingRepository;
import ch.lazymaple.f4j.repo.functional.OptionalResult;
import ch.lazymaple.f4j.repo.functional.Result;
import ch.lazymaple.f4j.repo.testsupport.domain.User;

/**
 * Functional repository for User entity.
 * A single-value lookup returns an OptionalResult, the other methods a Result.
 */
public interface FunctionalUserRepository
        extends FunctionalCrudRepository<User, Long>, FunctionalPagingAndSortingRepository<User, Long> {

    OptionalResult<User> findByEmail(String email);

    Result<List<User>> findByName(String name);

    Result<Long> countByActive(Boolean active);

    Result<Boolean> existsByEmail(String email);

    Result<Page<User>> findByActive(Boolean active, Pageable pageable);

    Result<Slice<User>> findByAgeGreaterThan(Integer age, Pageable pageable);

    Result<List<User>> findByName(String name, Pageable pageable);

    OptionalResult<User> findFirstByActive(Boolean active, Pageable pageable);
}
