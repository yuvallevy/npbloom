import { useState } from 'react';
import { UnpositionedAnchoredTree } from 'npbloom-core';
import TextOutputModal from './TextOutputModal.tsx';

const useTextOutputModal = () => {
  const [isOpen, setIsOpen] = useState(false);
  const [trees, setTrees] = useState<UnpositionedAnchoredTree[]>([]);

  const openTextOutputModal = (trees: UnpositionedAnchoredTree[]) => {
    setTrees(trees);
    setIsOpen(true);
  };

  const closeTextOutputModal = () => {
    setIsOpen(false);
  };

  const textOutputModalComponent = <TextOutputModal isOpen={isOpen} onClose={closeTextOutputModal} trees={trees} />;

  return { textOutputModalComponent, openTextOutputModal, closeTextOutputModal };
};

export default useTextOutputModal;
