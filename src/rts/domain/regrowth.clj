(ns rts.domain.regrowth)

(def growth-rates {:food {:spring 0.01 :summer 0.03 :autumn 0.0 :winter -0.1}})

(defn regrown [kind amount capacity season]
  (let [rate (get-in growth-rates [kind season] 0)]
    (-> rate
        (* capacity)
        (+ amount)
        (min capacity)
        (max 0))))
