package ch.lazymaple.f4j.repo.testsupport.example;

import org.springframework.data.repository.CrudRepository;
import org.springframework.data.repository.PagingAndSortingRepository;

import ch.lazymaple.f4j.repo.testsupport.domain.User;

/**
 * Example repository for User entity.
 * Exposes both CRUD and paging/sorting capabilities in a single interface.
 */
public interface UserRepository extends CrudRepository<User, Long>, PagingAndSortingRepository<User, Long> {}
