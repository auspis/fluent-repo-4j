package ch.lazymaple.f4j.repo.testsupport.fragment.mixed;

/** Non-aware fragment impl — no Fluent context, plain logic only. */
public class MixedPlainQueriesImpl implements MixedPlainQueries {

    @Override
    public String greetUser(String name) {
        return "Hello, " + name;
    }
}
