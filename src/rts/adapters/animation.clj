(ns rts.adapters.animation)

(defn unit-animations [old-state new-state]
  (let [old-units (:units old-state)]
    (into {}
          (for [[id unit] (:units new-state)
                :when (contains? old-units id)
                :let [from  (:position (get old-units id))
                      to (:position unit)]
                :when (not= from to)]
            [id {:from from :to to}]))))


