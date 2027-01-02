package ch.lazymaple.f4j.repo.testsupport.fragment.nonaware;

/**
 * Non-aware fragment implementation. Does NOT implement
 * {@link ch.lazymaple.f4j.repo.fragment.FluentRepositoryContextAware}.
 * Proves that the injection mechanism is opt-in and does not break regular fragments.
 */
public class PlainQueriesImpl implements PlainQueries {

    @Override
    public String greetUser(String name) {
        return "Hello, " + name;
    }
}
