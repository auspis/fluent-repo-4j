package ch.lazymaple.f4j.repo.testsupport.fragment.mixed;

import java.util.List;

import ch.lazymaple.f4j.repo.testsupport.domain.User;

/** Aware fragment interface for the mixed-fragment test. */
public interface MixedAwareQueries {

    List<User> findUsersByNameContaining(String namePart);
}
