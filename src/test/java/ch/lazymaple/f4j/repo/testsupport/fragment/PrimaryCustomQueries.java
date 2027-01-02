package ch.lazymaple.f4j.repo.testsupport.fragment;

import java.util.List;

import ch.lazymaple.f4j.repo.testsupport.domain.User;

/**
 * Custom query fragment for the primary datasource repository.
 */
public interface PrimaryCustomQueries {

    List<User> findUsersByNamePrefix(String prefix);
}
