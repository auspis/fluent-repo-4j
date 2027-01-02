package ch.lazymaple.f4j.repo.repository;

import java.util.List;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;

import ch.lazymaple.f4j.repo.functional.FunctionalCrudRepository;
import ch.lazymaple.f4j.repo.functional.FunctionalPagingAndSortingRepository;
import ch.lazymaple.f4j.repo.functional.OptionalResult;
import ch.lazymaple.f4j.repo.functional.Result;

public class FunctionalReadWriteFluentRepository<T, ID>
        implements FunctionalCrudRepository<T, ID>, FunctionalPagingAndSortingRepository<T, ID> {

    private final FunctionalReadFluentRepository<T, ID> readRepository;
    private final FunctionalWriteFluentRepository<T, ID> writeRepository;

    public FunctionalReadWriteFluentRepository(CoreRepositoryOperations<T, ID> core) {
        this.readRepository = new FunctionalReadFluentRepository<>(core);
        this.writeRepository = new FunctionalWriteFluentRepository<>(core);
    }

    @Override
    public OptionalResult<T> findById(ID id) {
        return readRepository.findById(id);
    }

    @Override
    public Result<Boolean> existsById(ID id) {
        return readRepository.existsById(id);
    }

    @Override
    public Result<List<T>> findAll() {
        return readRepository.findAll();
    }

    @Override
    public Result<List<T>> findAllById(Iterable<ID> ids) {
        return readRepository.findAllById(ids);
    }

    @Override
    public Result<Long> count() {
        return readRepository.count();
    }

    @Override
    public Result<List<T>> findAll(Sort sort) {
        return readRepository.findAll(sort);
    }

    @Override
    public Result<Page<T>> findAll(Pageable pageable) {
        return readRepository.findAll(pageable);
    }

    @Override
    public <S extends T> Result<S> save(S entity) {
        return writeRepository.save(entity);
    }

    @Override
    public <S extends T> Result<List<S>> saveAll(Iterable<S> entities) {
        return writeRepository.saveAll(entities);
    }

    @Override
    public Result<Boolean> deleteById(ID id) {
        return writeRepository.deleteById(id);
    }

    @Override
    public Result<Boolean> delete(T entity) {
        return writeRepository.delete(entity);
    }

    @Override
    public Result<Long> deleteAllById(Iterable<? extends ID> ids) {
        return writeRepository.deleteAllById(ids);
    }

    @Override
    public Result<Long> deleteAll(Iterable<? extends T> entities) {
        return writeRepository.deleteAll(entities);
    }

    @Override
    public Result<Long> deleteAll() {
        return writeRepository.deleteAll();
    }
}
