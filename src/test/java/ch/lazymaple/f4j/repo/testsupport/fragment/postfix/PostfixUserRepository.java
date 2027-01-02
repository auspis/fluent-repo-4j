package ch.lazymaple.f4j.repo.testsupport.fragment.postfix;

import org.springframework.data.repository.CrudRepository;

import ch.lazymaple.f4j.repo.testsupport.domain.User;

/**
 * Test repository with a custom fragment whose implementation uses a non-default postfix ("Custom").
 */
public interface PostfixUserRepository extends CrudRepository<User, Long>, PostfixQueries {}
