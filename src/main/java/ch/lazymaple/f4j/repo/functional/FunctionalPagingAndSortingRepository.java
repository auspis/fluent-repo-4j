package ch.lazymaple.f4j.repo.functional;

import java.util.List;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.data.repository.NoRepositoryBean;
import org.springframework.data.repository.Repository;

@NoRepositoryBean
public interface FunctionalPagingAndSortingRepository<T, ID> extends Repository<T, ID> {

    ReadResult<List<T>> findAll(Sort sort);

    ReadResult<Page<T>> findAll(Pageable pageable);
}
