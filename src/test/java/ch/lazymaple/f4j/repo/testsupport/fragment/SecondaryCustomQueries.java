package ch.lazymaple.f4j.repo.testsupport.fragment;

import java.util.List;

import ch.lazymaple.f4j.repo.testsupport.domain.User;

/**
 * Custom query fragment for the secondary datasource repository.
 */
public interface SecondaryCustomQueries {

    List<User> findUsersByNamePrefix(String prefix);
}
