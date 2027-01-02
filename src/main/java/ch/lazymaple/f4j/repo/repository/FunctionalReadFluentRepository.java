package ch.lazymaple.f4j.repo.repository;

import java.util.ArrayList;
import java.util.List;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;

import ch.lazymaple.f4j.repo.functional.Found;
import ch.lazymaple.f4j.repo.functional.FunctionalPagingAndSortingRepository;
import ch.lazymaple.f4j.repo.functional.FunctionalReadRepository;
import ch.lazymaple.f4j.repo.functional.NotFound;
import ch.lazymaple.f4j.repo.functional.OptionalResult;
import ch.lazymaple.f4j.repo.functional.Result;
import ch.lazymaple.f4j.repo.functional.Success;

public class FunctionalReadFluentRepository<T, ID>
        implements FunctionalReadRepository<T, ID>, FunctionalPagingAndSortingRepository<T, ID> {

    private final CoreRepositoryOperations<T, ID> core;

    public FunctionalReadFluentRepository(CoreRepositoryOperations<T, ID> core) {
        this.core = core;
    }

    @Override
    public OptionalResult<T> findById(ID id) {
        return core.getFailureHandler()
                .attemptOptional(() ->
                        core.findByIdRaw(id).<OptionalResult<T>>map(Found::new).orElseGet(NotFound::new));
    }

    @Override
    public Result<Boolean> existsById(ID id) {
        return core.getFailureHandler().attempt(() -> new Success<>(core.existsByIdRaw(id)));
    }

    @Override
    public Result<List<T>> findAll() {
        return findAll(Sort.unsorted());
    }

    @Override
    public Result<List<T>> findAll(Sort sort) {
        return core.getFailureHandler().attempt(() -> new Success<>(core.findAllRaw(sort, null)));
    }

    @Override
    public Result<Page<T>> findAll(Pageable pageable) {
        return core.getFailureHandler().attempt(() -> {
            if (pageable.isUnpaged()) {
                return new Success<>(new PageImpl<>(core.findAllRaw(pageable.getSort(), null)));
            }
            long totalElements = core.countRaw();
            List<T> content = totalElements == 0 || pageable.getOffset() >= totalElements
                    ? List.of()
                    : core.findAllRaw(pageable.getSort(), pageable);
            return new Success<>(new PageImpl<>(content, pageable, totalElements));
        });
    }

    @Override
    public Result<List<T>> findAllById(Iterable<ID> ids) {
        return core.getFailureHandler().attempt(() -> {
            List<T> results = new ArrayList<>();
            for (ID id : ids) {
                core.findByIdRaw(id).ifPresent(results::add);
            }
            return new Success<>(results);
        });
    }

    @Override
    public Result<Long> count() {
        return core.getFailureHandler().attempt(() -> new Success<>(core.countRaw()));
    }
}
