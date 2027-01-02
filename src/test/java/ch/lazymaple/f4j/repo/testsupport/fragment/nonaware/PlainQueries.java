package ch.lazymaple.f4j.repo.testsupport.fragment.nonaware;

/**
 * Custom fragment interface for testing that fragments NOT implementing
 * {@link ch.lazymaple.f4j.repo.fragment.FluentRepositoryContextAware}
 * still work normally alongside the context-injection mechanism.
 */
public interface PlainQueries {

    String greetUser(String name);
}
