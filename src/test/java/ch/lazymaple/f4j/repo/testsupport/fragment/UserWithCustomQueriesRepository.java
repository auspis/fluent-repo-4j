package ch.lazymaple.f4j.repo.testsupport.fragment;

import org.springframework.data.repository.CrudRepository;

import ch.lazymaple.f4j.repo.testsupport.domain.User;

/**
 * Test repository combining CRUD operations with custom fragment queries.
 */
public interface UserWithCustomQueriesRepository extends CrudRepository<User, Long>, UserCustomQueries {}
