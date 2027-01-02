package ch.lazymaple.f4j.repo.testsupport.fragment;

import java.util.List;

import ch.lazymaple.f4j.repo.testsupport.domain.User;

/**
 * Custom query fragment interface for testing custom repository fragment support.
 */
public interface UserCustomQueries {

    List<User> findUsersByNameContaining(String namePart);

    long countActiveUsers();
}
