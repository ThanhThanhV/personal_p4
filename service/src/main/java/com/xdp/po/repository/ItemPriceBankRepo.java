package com.xdp.po.repository;

import com.xdp.po.model.ItemPriceBank;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Set;

@Repository
public interface ItemPriceBankRepo extends JpaRepository<ItemPriceBank, Long> {

    List<ItemPriceBank> findByCompanyIdAndSupplierIn(Long companyId, Set<String> suppliers);

    List<ItemPriceBank> findByCompanyIdAndSupplier(Long companyId, String supplier);

    @Query(" Select ib from ItemPriceBank ib" +
            " where ib.companyId = :companyId " +
            " and (ib.itemId in :itemIds or -1L in :itemIds) " +
            " and (ib.supplier in :suppliers or '#' in :suppliers) ")
    List<ItemPriceBank> list(@Param("companyId") Long companyId,
                             @Param("itemIds") Set<Long> itemIds,
                             @Param("suppliers") List<String> suppliers);

    ItemPriceBank findTopByCompanyIdAndItemIdOrderByLastUpdateDesc(Long cid, Long itemId);

}
