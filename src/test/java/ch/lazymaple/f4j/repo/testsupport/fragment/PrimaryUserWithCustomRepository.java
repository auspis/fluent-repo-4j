package ch.lazymaple.f4j.repo.testsupport.fragment;

import org.springframework.data.repository.CrudRepository;

import ch.lazymaple.f4j.repo.testsupport.domain.User;

/**
 * Repository for the primary datasource with custom fragment queries.
 */
public interface PrimaryUserWithCustomRepository extends CrudRepository<User, Long>, PrimaryCustomQueries {}
