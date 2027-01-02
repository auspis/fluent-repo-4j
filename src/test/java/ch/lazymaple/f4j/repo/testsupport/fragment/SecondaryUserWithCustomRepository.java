package ch.lazymaple.f4j.repo.testsupport.fragment;

import org.springframework.data.repository.CrudRepository;

import ch.lazymaple.f4j.repo.testsupport.domain.User;

/**
 * Repository for the secondary datasource with custom fragment queries.
 */
public interface SecondaryUserWithCustomRepository extends CrudRepository<User, Long>, SecondaryCustomQueries {}
