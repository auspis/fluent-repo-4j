package ch.lazymaple.f4j.repo.testsupport.fragment.postfix;

import java.util.List;

import ch.lazymaple.f4j.repo.testsupport.domain.User;

/**
 * Custom fragment interface for testing non-default repositoryImplementationPostfix.
 * The implementation class is named {@code PostfixQueriesCustom} (not Impl).
 */
public interface PostfixQueries {

    List<User> findUsersByEmail(String email);
}
